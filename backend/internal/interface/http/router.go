package http

import (
	"net"
	"net/http"
	"time"

	"github.com/go-chi/chi/v5"

	"github.com/mosinaRZ/finance-sync-backend/internal/domain/entity"
	"github.com/mosinaRZ/finance-sync-backend/internal/domain/repository"

	"github.com/mosinaRZ/finance-sync-backend/internal/interface/http/handler"
	"github.com/mosinaRZ/finance-sync-backend/internal/interface/http/middleware"
	"github.com/mosinaRZ/finance-sync-backend/internal/pkg/response"
)

// RouterDependencies contains all HTTP-layer dependencies created by startup.
// The router owns no application state and does not construct repositories or usecases.
type RouterDependencies struct {
	AuthHandler       *handler.AuthHandler
	SyncHandler       *handler.SyncHandler
	AdminHandler      *handler.AdminHandler
	AdminPanelHandler *handler.AdminPanelHandler
	// AdminGate re-checks the caller's role in the database for every admin request.
	AdminGate     middleware.AdminGate
	DeviceHandler *handler.DeviceHandler
	LegalHandler  *handler.LegalHandler
	// AppConfigHandler serves GET /app-config (public). MinAppVersion makes the API answer 426
	// to app builds older than that version; empty disables the check.
	AppConfigHandler   *handler.AppConfigHandler
	MinAppVersion      string
	JWTSecret          string
	UserRepository     repository.UserRepository
	DeviceRepository   repository.DeviceRepository
	Env                string
	TrustedProxyCIDRs  []*net.IPNet
	CORSAllowedOrigins []string
	RateLimitStore     middleware.RateLimitStore
}

func NewRouter(deps RouterDependencies) *chi.Mux {
	r := chi.NewRouter()

	r.Use(middleware.RequestID)
	r.Use(middleware.ClientIPContext(deps.TrustedProxyCIDRs))
	r.Use(middleware.Logging)
	r.Use(middleware.Recover)
	r.Use(middleware.SecurityHeaders(deps.Env))
	r.Use(middleware.CORS(deps.CORSAllowedOrigins))

	store := deps.RateLimitStore
	if store == nil {
		store = middleware.NewMemoryRateLimitStore()
	}
	// All limiters share one store, so each needs its own key scope. Without it the first limiter
	// to see a client creates the bucket and every other limiter silently reuses its parameters.
	limits := limiterFactory{store: store, proxies: deps.TrustedProxyCIDRs}
	publicRateLimiter := limits.limiter("public", budget{500 * time.Millisecond, 120})
	protectedRateLimiter := limits.limiter("protected", budget{2 * time.Second, 30})
	// Restoring an account pulls 100 records per request: 20,000 records are 200 requests, which
	// this budget serves in under a minute. Each device has its own bucket under an account cap.
	syncDeviceLimiter := limits.limiter("sync-device", budget{500 * time.Millisecond, 100})
	syncAccountLimiter := limits.limiter("sync-account", budget{250 * time.Millisecond, 200})
	// The admin console loads several panels at once and refreshes them, so it gets its own, more
	// generous per-user budget instead of the tight one that protects ordinary client traffic.
	adminRateLimiter := limits.limiter("admin", budget{250 * time.Millisecond, 40})
	presence := middleware.Presence(deps.DeviceRepository, 45*time.Second)
	versionGate := middleware.MinAppVersion(deps.MinAppVersion)

	r.Group(func(r chi.Router) {
		r.Use(publicRateLimiter.LimitByIP)

		r.Get("/health", func(w http.ResponseWriter, _ *http.Request) {
			response.JSON(w, http.StatusOK, map[string]string{"status": "ok"})
		})

		if deps.AppConfigHandler != nil {
			r.Get("/app-config", deps.AppConfigHandler.Get)
		}

		if deps.LegalHandler != nil {
			r.Get("/privacy-policy", deps.LegalHandler.PrivacyPolicy)
			r.Get("/terms", deps.LegalHandler.Terms)
			r.Get("/licenses", deps.LegalHandler.Licenses)
			r.Get("/account-deletion", deps.LegalHandler.AccountDeletion)
		}
	})

	if h := deps.AuthHandler; h != nil {
		r.Group(func(r chi.Router) {
			r.Use(versionGate)
			// Every group has its own buckets, separate from the public routes above.
			otp := limits.auth("otp", otpPolicy, middleware.SubjectDestination)
			register := limits.auth("register", attemptPolicy, middleware.SubjectPhoneNumber)
			login := limits.auth("login", attemptPolicy, middleware.SubjectIdentifier)
			params := limits.auth("params", paramsPolicy, middleware.SubjectIdentifier)
			refresh := limits.auth("refresh", sessionPolicy, middleware.SubjectRefreshToken)
			logout := limits.auth("logout", sessionPolicy, middleware.SubjectRefreshToken)
			prepare := limits.auth("recovery", attemptPolicy, middleware.SubjectChallenge)
			reset := limits.auth("reset", attemptPolicy, middleware.SubjectRecovery)

			r.With(otp...).Post("/auth/otp/request", h.RequestOTP)
			r.With(register...).Post("/auth/register", h.Register)
			r.With(params...).Post("/auth/login/params", h.LoginParams)
			r.With(login...).Post("/auth/login", h.Login)
			r.With(refresh...).Post("/auth/refresh", h.Refresh)
			r.With(prepare...).Post("/auth/recovery/prepare", h.PrepareRecovery)
			r.With(reset...).Post("/auth/password/reset", h.ResetPassword)
			r.With(logout...).Post("/auth/logout", h.Logout)
		})
	}

	r.Group(func(r chi.Router) {
		r.Use(versionGate)
		r.Use(middleware.AuthWithDevices(deps.JWTSecret, deps.UserRepository, deps.DeviceRepository))

		if deps.SyncHandler != nil {
			r.With(syncDeviceLimiter.LimitByUserDevice, syncAccountLimiter.LimitByUser, presence).
				Post("/api/v1/sync", deps.SyncHandler.HandleSync)
		}
		r.Group(func(r chi.Router) {
			r.Use(protectedRateLimiter.LimitByUser)
			r.Use(presence)

			if deps.AuthHandler != nil {
				r.Post("/api/v1/auth/password/change", deps.AuthHandler.ChangePassword)
				r.Get("/api/v1/account/profile", deps.AuthHandler.GetProfile)
				r.Put("/api/v1/account/profile", deps.AuthHandler.UpdateProfile)
				// POST (not DELETE) because the password must travel in the body and some HTTP
				// clients, including Android's HttpURLConnection, do not send bodies with DELETE.
				r.Post("/api/v1/account/delete", deps.AuthHandler.DeleteAccount)
			}
			if deps.DeviceHandler != nil {
				r.Get("/api/v1/devices", deps.DeviceHandler.List)
				r.Get("/api/v1/devices/events", deps.DeviceHandler.Events)
				r.Delete("/api/v1/devices/{deviceID}", deps.DeviceHandler.Revoke)
			}
		})
	})

	if deps.AdminHandler != nil || deps.AdminPanelHandler != nil {
		r.Group(func(r chi.Router) {
			r.Use(versionGate)
			r.Use(middleware.AuthWithDevices(deps.JWTSecret, deps.UserRepository, deps.DeviceRepository))
			r.Use(adminRateLimiter.LimitByUser)
			r.Use(presence)
			r.Route("/api/v1/admin", func(r chi.Router) {
				r.Use(middleware.RequireRoles(entity.RoleAdmin))
				// Fails closed: without a gate every admin request is refused.
				r.Use(middleware.RequireActiveAdmin(deps.AdminGate))
				if deps.AdminHandler != nil {
					r.Put("/users/{userID}/role", deps.AdminHandler.UpdateUserRole)
				}
				if p := deps.AdminPanelHandler; p != nil {
					r.Get("/me", p.Me)
					r.Get("/users", p.ListUsers)
					r.Get("/users/{userID}", p.GetUser)
					// PUT (not PATCH): Android's HttpURLConnection cannot send PATCH.
					r.Put("/users/{userID}", p.UpdateUser)
					r.Delete("/users/{userID}", p.DeleteUser)
					r.Post("/users/{userID}/restore", p.RestoreUser)
					r.Post("/users/{userID}/unlock", p.UnlockUser)
					r.Post("/users/{userID}/revoke-sessions", p.RevokeSessions)
					r.Get("/events", p.Events)
					r.Get("/analytics", p.Analytics)
				}
			})
		})
	}

	return r
}
