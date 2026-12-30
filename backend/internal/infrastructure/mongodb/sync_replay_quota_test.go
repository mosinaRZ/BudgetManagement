package mongodb

import (
	"context"
	"fmt"
	"sync"
	"testing"
	"time"

	"github.com/stretchr/testify/assert"
	"github.com/stretchr/testify/require"
	"go.mongodb.org/mongo-driver/bson"

	"github.com/mosinaRZ/finance-sync-backend/internal/domain/repository"
)

// M-03: a retry re-encrypts with a fresh nonce and must still be recognised.
func TestSyncRepository_RetryWithFreshNonceReplaysTheVerdict(t *testing.T) {
	r, done := integrationRepo(t)
	defer done()
	ctx := context.Background()
	ts := time.Unix(100, 0).UTC()
	first, err := r.Sync(ctx, syncReq("batch-1", "A", 0, rec("x", 1, ts, false, "A")))
	require.NoError(t, err)
	retry := rec("x", 1, ts, false, "A")
	retry.Nonce, retry.Ciphertext = []byte("other-nonce"), []byte("other-cipher")
	second, err := r.Sync(ctx, syncReq("batch-1", "A", 0, retry))
	require.NoError(t, err)
	assert.Equal(t, first.Accepted, second.Accepted)
	assert.Empty(t, second.Conflicts)
}

// M-03: the log holds verdicts, not pages; pure pulls leave nothing; replays read fresh pages.
func TestSyncRepository_ReplayLogIsLight(t *testing.T) {
	r, done := integrationRepo(t)
	defer done()
	ctx := context.Background()
	ops := r.db.Collection(syncOperationsCollectionName)
	ts := time.Unix(100, 0).UTC()
	_, err := r.Sync(ctx, syncReq("push", "A", 0, rec("x", 1, ts, false, "A")))
	require.NoError(t, err)
	_, err = r.Sync(ctx, syncReq("pull", "B", 0))
	require.NoError(t, err)
	n, err := ops.CountDocuments(ctx, bson.M{})
	require.NoError(t, err)
	assert.EqualValues(t, 1, n)
	var doc bson.M
	require.NoError(t, ops.FindOne(ctx, bson.M{}).Decode(&doc))
	assert.NotContains(t, doc, "serverChanges")
	assert.NotContains(t, doc, "conflicts")

	_, err = r.Sync(ctx, syncReq("later", "B", 0, rec("y", 1, ts, false, "B")))
	require.NoError(t, err)
	replayed, err := r.Sync(ctx, syncReq("push", "A", 0, rec("x", 1, ts, false, "A")))
	require.NoError(t, err)
	assert.Len(t, replayed.ServerChanges, 2)
}

func TestSyncRepository_ReportsRemainingRecords(t *testing.T) {
	r, done := integrationRepo(t)
	defer done()
	ctx := context.Background()
	for batch := 0; batch < 3; batch++ {
		req := syncReq(fmt.Sprintf("seed-%d", batch), "A", 0)
		for i := 0; i < 100; i++ {
			req.Records = append(req.Records, rec(fmt.Sprintf("%d-%d", batch, i), 1, time.Unix(100, 0).UTC(), false, "A"))
		}
		_, err := r.Sync(ctx, req)
		require.NoError(t, err)
	}
	page, err := r.Sync(ctx, syncReq("pull", "B", 0))
	require.NoError(t, err)
	assert.True(t, page.HasMore)
	assert.EqualValues(t, 200, page.Remaining)
}

// P-02: hourly and daily caps per number, a service-wide cap, and no race past them.
func TestOTPQuotaLimits(t *testing.T) {
	r, done := integrationRepo(t)
	defer done()
	ctx := context.Background()
	require.NoError(t, r.db.Collection(otpQuotaCollectionName).Drop(ctx))
	q := NewOTPQuotaRepository(r.db)
	limits := repository.OTPSendLimits{PhoneHourly: 3, PhoneDaily: 5, GlobalHourly: 100, GlobalDaily: 100}
	start := time.Date(2027, 1, 1, 0, 10, 0, 0, time.UTC)

	reserve := func(phone string, at time.Time, l repository.OTPSendLimits) repository.OTPQuotaResult {
		out, err := q.Reserve(ctx, phone, at, l)
		require.NoError(t, err)
		return out
	}
	for i := 0; i < 3; i++ {
		assert.True(t, reserve("p", start.Add(time.Duration(i)*time.Minute), limits).Allowed)
	}
	refused := reserve("p", start.Add(10*time.Minute), limits)
	assert.False(t, refused.Allowed)
	assert.Equal(t, 50*time.Minute, refused.RetryAfter)
	later := start.Add(2 * time.Hour)
	assert.True(t, reserve("p", later, limits).Allowed)
	assert.True(t, reserve("p", later.Add(time.Minute), limits).Allowed)
	daily := reserve("p", later.Add(2*time.Minute), limits)
	assert.False(t, daily.Allowed)
	assert.Greater(t, daily.RetryAfter, 20*time.Hour)

	// Concurrent requests for one number cannot exceed the cap.
	var wg sync.WaitGroup
	results := make(chan bool, 20)
	for i := 0; i < 20; i++ {
		wg.Add(1)
		go func() {
			defer wg.Done()
			out, err := q.Reserve(ctx, "race", start, limits)
			assert.NoError(t, err)
			results <- out.Allowed
		}()
	}
	wg.Wait()
	close(results)
	allowed := 0
	for ok := range results {
		if ok {
			allowed++
		}
	}
	assert.Equal(t, 3, allowed)

	// The service-wide cap refuses without charging the number.
	require.NoError(t, r.db.Collection(otpQuotaCollectionName).Drop(ctx))
	global := repository.OTPSendLimits{PhoneHourly: 1, PhoneDaily: 1, GlobalHourly: 2, GlobalDaily: 10}
	assert.True(t, reserve("a", start, global).Allowed)
	assert.True(t, reserve("b", start, global).Allowed)
	full := reserve("c", start, global)
	assert.False(t, full.Allowed)
	assert.True(t, full.Global)
	assert.True(t, reserve("c", start.Add(time.Hour), global).Allowed)

	daysCap := repository.OTPSendLimits{GlobalHourly: 10, GlobalDaily: 3}
	assert.False(t, reserve("d", start.Add(time.Hour), daysCap).Allowed)
}
