package http_test

import (
	"context"
	"encoding/json"
	"fmt"
	"net/http"
	"net/http/httptest"
	"os"
	"strconv"
	"strings"
	"testing"
	"time"

	"github.com/go-playground/validator/v10"
	"github.com/stretchr/testify/assert"
	"github.com/stretchr/testify/require"
	"go.mongodb.org/mongo-driver/bson"

	"github.com/mosinaRZ/finance-sync-backend/internal/domain/entity"
	infraauth "github.com/mosinaRZ/finance-sync-backend/internal/infrastructure/auth"
	"github.com/mosinaRZ/finance-sync-backend/internal/infrastructure/mongodb"
	httpiface "github.com/mosinaRZ/finance-sync-backend/internal/interface/http"
	"github.com/mosinaRZ/finance-sync-backend/internal/interface/http/handler"
	"github.com/mosinaRZ/finance-sync-backend/internal/interface/http/middleware"
	"github.com/mosinaRZ/finance-sync-backend/internal/usecase/mocks"
	syncUsecase "github.com/mosinaRZ/finance-sync-backend/internal/usecase/sync"
)

const testSecret = "01234567890123456789012345678901"

func send(r http.Handler, path, remote, body string, header ...string) *httptest.ResponseRecorder {
	req := httptest.NewRequest(http.MethodPost, path, strings.NewReader(body))
	req.RemoteAddr = remote
	for i := 0; i+1 < len(header); i += 2 {
		req.Header.Set(header[i], header[i+1])
	}
	rec := httptest.NewRecorder()
	r.ServeHTTP(rec, req)
	return rec
}

func authRouter() http.Handler {
	return httpiface.NewRouter(httpiface.RouterDependencies{
		AuthHandler: handler.NewAuthHandler(nil, validator.New(), &fakeOTPService{}), JWTSecret: testSecret,
	})
}

// H-01: many subscribers behind one carrier address must not block each other.
func TestOTPFromOneCarrierAddressServesManyPhones(t *testing.T) {
	r := authRouter()
	for i := 0; i < 25; i++ {
		body := fmt.Sprintf(`{"destination":"+98912000%04d","channel":"sms","purpose":"REGISTER"}`, i)
		require.Equal(t, http.StatusOK, send(r, "/auth/otp/request", "203.0.113.9:1", body).Code, "subscriber %d", i)
	}
}

// H-01: refresh has its own bucket; other traffic from the address does not sign users out.
// Brute force stays bounded per account even when spread over many addresses.
func TestAuthBuckets(t *testing.T) {
	r := authRouter()
	// The handler has no use case, so requests that pass the limiter fail validation (400).
	for i := 0; i < 100; i++ {
		send(r, "/auth/login", "203.0.113.9:1", fmt.Sprintf(`{"identifier":"+98913000%04d"}`, i))
	}
	assert.Equal(t, http.StatusTooManyRequests, send(r, "/auth/login", "203.0.113.9:1", `{"identifier":"+989140000000"}`).Code, "a flood from one address is bounded")
	for i := 0; i < 50; i++ {
		got := send(r, "/auth/refresh", "203.0.113.9:1", fmt.Sprintf(`{"refresh_token":"","device_id":"%d"}`, i)).Code
		require.NotEqual(t, http.StatusTooManyRequests, got, "refresh %d", i)
	}

	limited := 0
	for i := 0; i < 20; i++ {
		rec := send(r, "/auth/login", fmt.Sprintf("198.51.100.%d:1", i), `{"identifier":"+989121234567"}`)
		if rec.Code == http.StatusTooManyRequests {
			limited++
		}
	}
	assert.Equal(t, 10, limited, "guessing one account is limited across addresses")

	limited = 0
	for i := 0; i < 20; i++ {
		body := fmt.Sprintf(`{"identifier":"+98915000%04d"}`, i)
		if send(r, "/auth/login", "192.0.2.77:1", body, middleware.DeviceIDHeader, "one-device").Code == http.StatusTooManyRequests {
			limited++
		}
	}
	assert.Equal(t, 5, limited, "one device cannot spray many accounts")
}

// M-02: restoring 20,000 records, honouring Retry-After, takes about a minute, not 20 minutes.
// Real router, limiter and MongoDB; only the limiter's clock is simulated.
func TestRestoreTwentyThousandRecords(t *testing.T) {
	uri := os.Getenv("MONGO_TEST_URI")
	if uri == "" {
		t.Skip("MONGO_TEST_URI is not set")
	}
	ctx := context.Background()
	client, err := mongodb.NewClient(ctx, uri)
	require.NoError(t, err)
	db := client.Database("cidna_restore_test")
	require.NoError(t, db.Drop(ctx))
	defer func() { _ = db.Drop(ctx); _ = mongodb.Disconnect(client) }()
	require.NoError(t, mongodb.EnsureIndexes(ctx, db))

	const total = 20_000
	docs := make([]any, total)
	for i := range docs {
		docs[i] = bson.M{"userId": "user-1", "entityType": "TRANSACTION", "entityId": fmt.Sprintf("00000000-0000-0000-0000-%012d", i),
			"ciphertext": []byte("cipher"), "nonce": []byte("nonce"), "version": 1, "updatedAt": time.Unix(100, 0).UTC(),
			"isDeleted": false, "deviceId": "old", "serverRevision": int64(i + 1), "encryptionKeyVersion": 1}
	}
	_, err = db.Collection("sync_records").InsertMany(ctx, docs)
	require.NoError(t, err)

	now := time.Unix(1_000_000, 0)
	var waited time.Duration
	r := httpiface.NewRouter(httpiface.RouterDependencies{
		SyncHandler:    handler.NewSyncHandler(syncUsecase.NewSyncUsecase(mongodb.NewSyncRepository(client, db)), validator.New()),
		JWTSecret:      testSecret,
		UserRepository: &mocks.MockUserRepository{},
		RateLimitStore: middleware.NewMemoryRateLimitStoreWithClock(func() time.Time { return now }),
	})
	token, err := infraauth.GenerateAccessTokenForDevice("user-1", entity.RoleUser, 0, "new", time.Hour, testSecret)
	require.NoError(t, err)

	cursor, received := "", 0
	for request := 0; ; request++ {
		body := fmt.Sprintf(`{"protocolVersion":1,"schemaVersion":1,"requestId":"r%d","deviceId":"new","cursor":"%s","changes":[]}`, request, cursor)
		rec := send(r, "/api/v1/sync", "203.0.113.9:1", body, "Authorization", "Bearer "+token)
		if rec.Code == http.StatusTooManyRequests {
			seconds, err := strconv.Atoi(rec.Header().Get("Retry-After"))
			require.NoError(t, err, "429 must say how long to wait")
			now = now.Add(time.Duration(seconds) * time.Second)
			waited += time.Duration(seconds) * time.Second
			require.Less(t, waited, 2*time.Minute, "restore is throttled far too hard (%d records so far)", received)
			continue
		}
		require.Equal(t, http.StatusOK, rec.Code, rec.Body.String())
		page := decodePage(t, rec)
		received += len(page.Changes)
		cursor = page.NextCursor
		if !page.HasMore {
			break
		}
		assert.EqualValues(t, total-received, page.Remaining)
	}
	assert.Equal(t, total, received)
	t.Logf("200 pages, simulated waiting %s", waited)
}

type restorePage struct {
	Changes    []struct{} `json:"changes"`
	NextCursor string     `json:"nextCursor"`
	HasMore    bool       `json:"hasMore"`
	Remaining  int64      `json:"remaining"`
}

func decodePage(t *testing.T, rec *httptest.ResponseRecorder) restorePage {
	t.Helper()
	var page restorePage
	require.NoError(t, json.Unmarshal(rec.Body.Bytes(), &page))
	return page
}
