package http_test

import (
	"context"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
	"time"

	"github.com/go-playground/validator/v10"

	infraauth "github.com/mosinaRZ/finance-sync-backend/internal/infrastructure/auth"
	httpiface "github.com/mosinaRZ/finance-sync-backend/internal/interface/http"
	"github.com/mosinaRZ/finance-sync-backend/internal/interface/http/handler"
	authUsecase "github.com/mosinaRZ/finance-sync-backend/internal/usecase/auth"
	"github.com/mosinaRZ/finance-sync-backend/internal/usecase/mocks"
	syncUsecase "github.com/mosinaRZ/finance-sync-backend/internal/usecase/sync"
)

func TestRouterHealthIsPublic(t *testing.T) {
	r := httpiface.NewRouter(httpiface.RouterDependencies{JWTSecret: "01234567890123456789012345678901"})
	req := httptest.NewRequest(http.MethodGet, "/health", nil)
	rec := httptest.NewRecorder()
	r.ServeHTTP(rec, req)
	if rec.Code != http.StatusOK {
		t.Fatalf("status = %d, want 200", rec.Code)
	}
}

func TestRouterProtectsSyncEndpoint(t *testing.T) {
	secret := "01234567890123456789012345678901"
	validate := validator.New()
	syncUC := syncUsecase.NewSyncUsecase(&mocks.MockSyncRepository{})
	syncHandler := handler.NewSyncHandler(syncUC, validate)
	r := httpiface.NewRouter(httpiface.RouterDependencies{SyncHandler: syncHandler, JWTSecret: secret, UserRepository: &mocks.MockUserRepository{}})

	unauthenticated := httptest.NewRequest(http.MethodPost, "/api/v1/sync", nil)
	unauthenticatedRec := httptest.NewRecorder()
	r.ServeHTTP(unauthenticatedRec, unauthenticated)
	if unauthenticatedRec.Code != http.StatusUnauthorized {
		t.Fatalf("unauthenticated status = %d, want 401", unauthenticatedRec.Code)
	}

	token, err := infraauth.GenerateAccessToken("user-1", time.Minute, secret)
	if err != nil {
		t.Fatal(err)
	}
	authenticated := httptest.NewRequest(http.MethodPost, "/api/v1/sync", nil)
	authenticated.Header.Set("Authorization", "Bearer "+token)
	authenticatedRec := httptest.NewRecorder()
	r.ServeHTTP(authenticatedRec, authenticated)
	if authenticatedRec.Code == http.StatusUnauthorized {
		t.Fatal("valid access token was rejected by router authentication")
	}
}

type fakeOTPService struct{ calls int }

func (f *fakeOTPService) Request(context.Context, authUsecase.RequestOTPInput) (authUsecase.RequestOTPOutput, error) {
	f.calls++
	return authUsecase.RequestOTPOutput{ChallengeID: "c", ExpiresAt: 1}, nil
}
func (f *fakeOTPService) Verify(context.Context, authUsecase.VerifyOTPInput) (string, error) {
	return "", nil
}

// The OTP limit is per phone number; neighbours behind the same address are not affected.
func TestRouterEnforcesOTPRateLimitPerPhone(t *testing.T) {
	otp := &fakeOTPService{}
	r := httpiface.NewRouter(httpiface.RouterDependencies{
		AuthHandler: handler.NewAuthHandler(nil, validator.New(), otp),
		JWTSecret:   "01234567890123456789012345678901",
	})
	post := func(remote, phone string) int {
		body := strings.NewReader(`{"destination":"` + phone + `","channel":"sms","purpose":"REGISTER"}`)
		req := httptest.NewRequest(http.MethodPost, "/auth/otp/request", body)
		req.RemoteAddr = remote
		rec := httptest.NewRecorder()
		r.ServeHTTP(rec, req)
		if rec.Code == http.StatusTooManyRequests && rec.Header().Get("Retry-After") == "" {
			t.Fatal("429 without Retry-After")
		}
		return rec.Code
	}
	const shared = "203.0.113.50:5555"
	for i := 1; i <= 3; i++ {
		if got := post(shared, "+989121234567"); got != http.StatusOK {
			t.Fatalf("OTP request %d: status %d, want 200", i, got)
		}
	}
	// The same number in another spelling, and from another address, is the same subject.
	if got := post("198.51.100.1:1", " +989121234567 "); got != http.StatusTooManyRequests {
		t.Fatalf("4th OTP request for one number: status %d, want 429", got)
	}
	if otp.calls != 3 {
		t.Fatalf("OTP service reached %d times, want 3", otp.calls)
	}
	if got := post(shared, "+989121234568"); got != http.StatusOK {
		t.Fatalf("neighbour behind the same address: status %d, want 200", got)
	}
}
