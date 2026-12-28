package handler_test

// End-to-end contract tests (HTTP -> usecase -> MongoDB). They need a replica set and are
// skipped without MONGO_TEST_URI.

import (
	"context"
	"encoding/base64"
	"encoding/json"
	"fmt"
	"net/http"
	"net/http/httptest"
	"os"
	"strings"
	"testing"
	"time"

	"github.com/go-playground/validator/v10"
	"github.com/stretchr/testify/assert"
	"github.com/stretchr/testify/require"
	"go.mongodb.org/mongo-driver/mongo"

	"github.com/mosinaRZ/finance-sync-backend/internal/domain/entity"
	"github.com/mosinaRZ/finance-sync-backend/internal/infrastructure/mongodb"
	"github.com/mosinaRZ/finance-sync-backend/internal/interface/http/contextkeys"
	"github.com/mosinaRZ/finance-sync-backend/internal/interface/http/handler"
	authUsecase "github.com/mosinaRZ/finance-sync-backend/internal/usecase/auth"
	"github.com/mosinaRZ/finance-sync-backend/internal/usecase/mocks"
	syncUsecase "github.com/mosinaRZ/finance-sync-backend/internal/usecase/sync"
)

func contractDB(t *testing.T) (*mongo.Client, *mongo.Database) {
	t.Helper()
	uri := os.Getenv("MONGO_TEST_URI")
	if uri == "" {
		t.Skip("MONGO_TEST_URI is not set; a MongoDB replica set is required")
	}
	ctx, cancel := context.WithTimeout(context.Background(), 15*time.Second)
	defer cancel()
	client, err := mongodb.NewClient(ctx, uri)
	require.NoError(t, err)
	db := client.Database(fmt.Sprintf("contract_test_%d", time.Now().UnixNano()))
	require.NoError(t, mongodb.EnsureIndexes(context.Background(), db))
	t.Cleanup(func() {
		_ = db.Drop(context.Background())
		_ = mongodb.Disconnect(client)
	})
	return client, db
}

func authedCall(t *testing.T, h http.HandlerFunc, userID, method, body string) (int, map[string]any) {
	t.Helper()
	req := httptest.NewRequest(method, "/", strings.NewReader(body))
	req = req.WithContext(contextkeys.WithUserID(req.Context(), userID))
	rec := httptest.NewRecorder()
	h(rec, req)
	var out map[string]any
	require.NoError(t, json.Unmarshal(rec.Body.Bytes(), &out), rec.Body.String())
	if data, ok := out["data"].(map[string]any); ok {
		out = data
	}
	return rec.Code, out
}

func syncBody(requestID, cursor string, versions map[string]int) string {
	b64 := base64.StdEncoding.EncodeToString
	changes := []map[string]any{}
	for id, version := range versions {
		changes = append(changes, map[string]any{
			"entityType": "TRANSACTION", "entityId": id, "version": version,
			"ciphertext": b64([]byte("cipher-" + requestID)), "nonce": b64([]byte("nonce")),
			"isDeleted": false, "updatedAt": "2026-01-01T00:00:00Z", "encryptionKeyVersion": 1,
		})
	}
	raw, _ := json.Marshal(map[string]any{
		"protocolVersion": 1, "schemaVersion": 1, "requestId": requestID,
		"deviceId": "device-a", "cursor": cursor, "changes": changes,
	})
	return string(raw)
}

func TestSyncResponseListsAcceptedChanges(t *testing.T) {
	client, db := contractDB(t)
	h := handler.NewSyncHandler(syncUsecase.NewSyncUsecase(mongodb.NewSyncRepository(client, db)), validator.New())
	const stale = "11111111-1111-4111-8111-111111111111"
	const fresh = "22222222-2222-4222-8222-222222222222"

	code, _ := authedCall(t, h.HandleSync, "user-1", http.MethodPost, syncBody("r1", "", map[string]int{stale: 5}))
	require.Equal(t, 200, code)

	// The cursor is far ahead, so the pulled page cannot be used as an acknowledgement.
	body := syncBody("r2", "1000", map[string]int{stale: 2, fresh: 1})
	code, out := authedCall(t, h.HandleSync, "user-1", http.MethodPost, body)
	require.Equal(t, 200, code)
	require.Contains(t, out, "accepted")
	accepted := out["accepted"].([]any)
	require.Len(t, accepted, 1, "the stale version is a conflict, not accepted")
	ack := accepted[0].(map[string]any)
	assert.Equal(t, fresh, ack["entityId"])
	assert.Equal(t, "TRANSACTION", ack["entityType"])
	assert.EqualValues(t, 1, ack["version"])
	assert.Greater(t, ack["serverRevision"].(float64), float64(0))

	// A retried request (lost response) must get the same acknowledgements.
	_, replay := authedCall(t, h.HandleSync, "user-1", http.MethodPost, body)
	assert.Equal(t, out["accepted"], replay["accepted"])

	// The same content under a new request id is an idempotent no-op and still acknowledged.
	same := strings.Replace(body, `"requestId":"r2"`, `"requestId":"r3"`, 1)
	_, again := authedCall(t, h.HandleSync, "user-1", http.MethodPost, same)
	assert.Equal(t, out["accepted"], again["accepted"])
}

func profileFixture(t *testing.T, gender entity.Gender, birthDate string) (*handler.AuthHandler, string) {
	t.Helper()
	_, db := contractDB(t)
	users := mongodb.NewUserRepository(db)
	u := &entity.User{Role: entity.RoleUser, PhoneHash: "hash", PhoneNumber: "+989120000000",
		FirstName: "Sara", LastName: "Old", Gender: gender, BirthDate: birthDate,
		CreatedAt: time.Now().UTC(), UpdatedAt: time.Now().UTC()}
	require.NoError(t, users.Create(context.Background(), u))
	svc := authUsecase.NewService(users, &mocks.MockRefreshTokenRepository{}, authUsecase.Keys{JWTSecret: strings.Repeat("j", 40), PhoneHashKey: strings.Repeat("p", 40), OTPCodeKey: strings.Repeat("o", 40), DecoySaltKey: strings.Repeat("d", 40)}, time.Minute, time.Hour)
	return handler.NewAuthHandler(svc, validator.New()), u.ID
}

func TestProfileUpdateWithoutGenderIsAcceptedAndKeepsIt(t *testing.T) {
	h, id := profileFixture(t, entity.GenderFemale, "2000-01-02")
	code, out := authedCall(t, h.UpdateProfile, id, http.MethodPut, `{"first_name":"Sara","last_name":"New"}`)
	require.Equal(t, 200, code, out)
	assert.Equal(t, "female", out["gender"])
	assert.Equal(t, "New", out["last_name"])
	assert.Equal(t, "2000-01-02", out["birth_date"], "an omitted birth date must be kept")
}

func TestProfileBlankGenderNeverAnsweredStaysUnanswered(t *testing.T) {
	h, id := profileFixture(t, "", "")
	code, out := authedCall(t, h.UpdateProfile, id, http.MethodPut, `{"first_name":"Sara","last_name":"New","gender":""}`)
	require.Equal(t, 200, code, out)
	assert.Equal(t, "", out["gender"], "the server must not invent an answer")
}

func TestProfileExplicitEmptyBirthDateClearsAndBadValuesAreRejected(t *testing.T) {
	h, id := profileFixture(t, entity.GenderMale, "2000-01-02")
	code, out := authedCall(t, h.UpdateProfile, id, http.MethodPut, `{"birth_date":""}`)
	require.Equal(t, 200, code, out)
	assert.Nil(t, out["birth_date"])
	assert.Equal(t, "Sara", out["first_name"], "omitted names are kept")
	for _, body := range []string{`{"gender":"x"}`, `{"birth_date":"2000/01/02"}`, `{"birth_date":"2999-01-01"}`} {
		code, _ = authedCall(t, h.UpdateProfile, id, http.MethodPut, body)
		assert.Equal(t, 400, code, body)
	}
}

func TestThousandRecordsInBatchesAreAllAcknowledged(t *testing.T) {
	client, db := contractDB(t)
	h := handler.NewSyncHandler(syncUsecase.NewSyncUsecase(mongodb.NewSyncRepository(client, db)), validator.New())
	acknowledged := map[string]bool{}
	cursor := ""
	for batch := 0; batch < 10; batch++ {
		versions := map[string]int{}
		for i := 0; i < 100; i++ {
			versions[fmt.Sprintf("00000000-0000-4000-8000-%012d", batch*100+i)] = 1
		}
		code, out := authedCall(t, h.HandleSync, "user-1", http.MethodPost, syncBody(fmt.Sprintf("b%d", batch), cursor, versions))
		require.Equal(t, 200, code, out)
		for _, a := range out["accepted"].([]any) {
			acknowledged[a.(map[string]any)["entityId"].(string)] = true
		}
		cursor = out["nextCursor"].(string)
	}
	assert.Len(t, acknowledged, 1000)
}
