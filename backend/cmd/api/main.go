package main

import (
	"context"
	"errors"
	"fmt"
	"net"
	"net/http"
	"os"
	"os/signal"
	"strings"
	"syscall"
	"time"

	"github.com/go-playground/validator/v10"

	"github.com/mosinaRZ/finance-sync-backend/internal/domain/repository"
	infraauth "github.com/mosinaRZ/finance-sync-backend/internal/infrastructure/auth"
	"github.com/mosinaRZ/finance-sync-backend/internal/infrastructure/config"
	"github.com/mosinaRZ/finance-sync-backend/internal/infrastructure/logger"
	"github.com/mosinaRZ/finance-sync-backend/internal/infrastructure/mongodb"
	"github.com/mosinaRZ/finance-sync-backend/internal/infrastructure/notification"
	httpiface "github.com/mosinaRZ/finance-sync-backend/internal/interface/http"
	"github.com/mosinaRZ/finance-sync-backend/internal/interface/http/handler"
	"github.com/mosinaRZ/finance-sync-backend/internal/interface/http/middleware"
	adminUsecase "github.com/mosinaRZ/finance-sync-backend/internal/usecase/admin"
	authUsecase "github.com/mosinaRZ/finance-sync-backend/internal/usecase/auth"
	deviceUsecase "github.com/mosinaRZ/finance-sync-backend/internal/usecase/device"
	syncUsecase "github.com/mosinaRZ/finance-sync-backend/internal/usecase/sync"
)

func main() {
	if err := run(); err != nil {
		fmt.Fprintf(os.Stderr, "server error: %v\n", err)
		os.Exit(1)
	}
}

func run() error {
	cfg, err := config.Load()
	if err != nil {
		return fmt.Errorf("configuration error: %w", err)
	}

	log := logger.New(cfg.Env)
	log.Info("Starting finance sync service", "env", cfg.Env, "port", cfg.HTTPPort)

	startupCtx, startupCancel := context.WithTimeout(context.Background(), 30*time.Second)
	defer startupCancel()

	mongoClient, err := mongodb.NewClient(startupCtx, cfg.MongoURI)
	if err != nil {
		return fmt.Errorf("failed to initialize database: %w", err)
	}
	mongoConnected := true
	defer func() {
		if mongoConnected {
			if err := mongodb.Disconnect(mongoClient); err != nil {
				log.Error("Failed to disconnect mongo after startup failure", "error", err)
			}
		}
	}()

	db := mongoClient.Database(cfg.MongoDBName)
	if err := mongodb.EnsureIndexes(startupCtx, db); err != nil {
		return fmt.Errorf("failed to ensure database indexes: %w", err)
	}

	// Password hashing is memory-hungry (64 MiB each) and reachable without authentication.
	infraauth.ConfigureArgon2(cfg.Argon2MaxConcurrent, cfg.Argon2MaxWaiting, infraauth.DefaultArgon2MaxWait)

	validate := validator.New()
	quota := repository.DefaultSyncQuota()
	if cfg.SyncMaxRecords > 0 {
		quota.MaxRecords = cfg.SyncMaxRecords
	}
	if cfg.SyncMaxBytes > 0 {
		quota.MaxBytes = cfg.SyncMaxBytes
	}
	syncRepo := mongodb.NewSyncRepository(mongoClient, db).WithQuota(quota)
	deviceRepo := mongodb.NewDeviceRepository(db)
	syncUC := syncUsecase.NewSyncUsecase(syncRepo, deviceRepo)
	syncHandler := handler.NewSyncHandler(syncUC, validate)
	otpRepo := mongodb.NewOTPRepository(db)
	delivery := notification.New(notification.Config{SMSWebhookURL: cfg.SMSWebhookURL, SMSAuthToken: cfg.SMSAuthToken, SMSFromNumber: cfg.SMSFromNumber, SMSPatternCode: cfg.SMSPatternCode, DevLog: cfg.DevLogOTP})
	keys := authUsecase.Keys{JWTSecret: cfg.JWTSecret, PhoneHashKey: cfg.PhoneHashKey, OTPCodeKey: cfg.OTPCodeKey, DecoySaltKey: cfg.DecoySaltKey}
	if err := keys.Validate(); err != nil {
		return fmt.Errorf("invalid server keys: %w", err)
	}
	otpUC := authUsecase.NewOTPService(otpRepo, delivery, keys, cfg.OTPExpiry)

	smsLimits := repository.DefaultOTPSendLimits()
	for _, l := range []struct{ configured, dst *int }{
		{&cfg.OTPPhoneHourly, &smsLimits.PhoneHourly}, {&cfg.OTPPhoneDaily, &smsLimits.PhoneDaily},
		{&cfg.OTPGlobalHourly, &smsLimits.GlobalHourly}, {&cfg.OTPGlobalDaily, &smsLimits.GlobalDaily},
	} {
		if *l.configured > 0 {
			*l.dst = *l.configured
		}
	}
	otpUC.SetSendQuota(mongodb.NewOTPQuotaRepository(db), smsLimits)

	userRepo := mongodb.NewUserRepository(db)
	refreshRepo := mongodb.NewRefreshTokenRepository(db)
	recoverySessionRepo := mongodb.NewRecoverySessionRepository(db)
	authUC := authUsecase.NewService(userRepo, refreshRepo, keys, cfg.JWTAccessTTL, cfg.JWTRefreshTTL, otpUC)
	authUC.SetDeviceRepository(deviceRepo)
	deviceEventRepo := mongodb.NewDeviceEventRepository(db)
	authUC.SetDeviceEventRepository(deviceEventRepo)
	authUC.SetRecoverySessionRepository(recoverySessionRepo)
	securityRepo := mongodb.NewSecurityEventRepository(db)
	authUC.SetSecurityEventRepository(securityRepo)
	auditRepo := mongodb.NewAuditLogRepository(db)
	roleUC := adminUsecase.NewRoleService(userRepo, auditRepo)
	deviceUC := deviceUsecase.NewService(deviceRepo, refreshRepo)
	deviceUC.SetEventRepository(deviceEventRepo)
	deviceUC.SetSecurityEventRepository(securityRepo)
	adminQueries := mongodb.NewAdminQueryRepository(db)
	roleUC.SetAdminCounter(adminQueries)
	panelUC := adminUsecase.NewPanelService(userRepo, adminQueries, securityRepo, refreshRepo, auditRepo)
	authHandler := handler.NewAuthHandler(authUC, validate, otpUC)

	trustedProxies, err := parseCIDRs(cfg.TrustedProxyCIDRs)
	if err != nil {
		return fmt.Errorf("invalid TRUSTED_PROXY_CIDRS: %w", err)
	}
	// Single-node deployment: rate-limit state lives in process memory.
	rateStore := middleware.NewMemoryRateLimitStore()
	corsOrigins := splitCSV(cfg.CORSAllowedOrigins)
	router := httpiface.NewRouter(httpiface.RouterDependencies{
		AuthHandler: authHandler, SyncHandler: syncHandler, AdminHandler: handler.NewAdminHandler(roleUC, validate),
		AdminPanelHandler: handler.NewAdminPanelHandler(panelUC), AdminGate: panelUC,
		DeviceHandler: handler.NewDeviceHandler(deviceUC), LegalHandler: handler.NewLegalHandler(""), JWTSecret: cfg.JWTSecret,
		AppConfigHandler: handler.NewAppConfigHandler(handler.AppConfig{MinVersion: cfg.AppUpdate.MinVersion, LatestVersion: cfg.AppUpdate.LatestVersion, UpdateURLs: cfg.AppUpdate.UpdateURLs}),
		MinAppVersion:    cfg.AppUpdate.MinVersion, UserRepository: userRepo, DeviceRepository: deviceRepo, Env: cfg.Env,
		TrustedProxyCIDRs: trustedProxies, CORSAllowedOrigins: corsOrigins, RateLimitStore: rateStore,
	})

	srv := &http.Server{
		Addr:              fmt.Sprintf(":%s", cfg.HTTPPort),
		Handler:           router,
		ReadHeaderTimeout: 5 * time.Second,
		ReadTimeout:       15 * time.Second,
		WriteTimeout:      15 * time.Second,
		IdleTimeout:       60 * time.Second,
	}

	serverErrors := make(chan error, 1)
	go func() {
		log.Info("HTTP server is listening", "address", srv.Addr, "tls", cfg.ServeTLS, "tlsTerminatedByProxy", cfg.TLSTerminatedByProxy)
		if cfg.ServeTLS {
			serverErrors <- srv.ListenAndServeTLS(cfg.TLSCertFile, cfg.TLSKeyFile)
			return
		}
		serverErrors <- srv.ListenAndServe()
	}()

	shutdown := make(chan os.Signal, 1)
	signal.Notify(shutdown, os.Interrupt, syscall.SIGTERM)
	defer signal.Stop(shutdown)

	select {
	case err := <-serverErrors:
		if !errors.Is(err, http.ErrServerClosed) {
			return fmt.Errorf("http server error: %w", err)
		}
	case sig := <-shutdown:
		log.Info("Starting graceful shutdown", "signal", sig.String())
		shutdownCtx, cancel := context.WithTimeout(context.Background(), 10*time.Second)
		err := srv.Shutdown(shutdownCtx)
		cancel()
		if err != nil {
			log.Error("Could not gracefully shutdown server", "error", err)
			if closeErr := srv.Close(); closeErr != nil {
				log.Error("Could not close server", "error", closeErr)
			}
		}
	}

	if err := mongodb.Disconnect(mongoClient); err != nil {
		return fmt.Errorf("failed to disconnect mongo: %w", err)
	}
	mongoConnected = false
	log.Info("Server stopped")
	return nil
}

func parseCIDRs(raw string) ([]*net.IPNet, error) {
	var out []*net.IPNet
	for _, item := range splitCSV(raw) {
		_, n, err := net.ParseCIDR(item)
		if err != nil {
			return nil, fmt.Errorf("%q: %w", item, err)
		}
		out = append(out, n)
	}
	return out, nil
}
func splitCSV(raw string) []string {
	var out []string
	for _, v := range strings.Split(raw, ",") {
		if v = strings.TrimSpace(v); v != "" {
			out = append(out, v)
		}
	}
	return out
}
