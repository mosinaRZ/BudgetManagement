package mongodb

import (
	"context"
	"fmt"
	"os"
	"sync"
	"testing"
	"time"

	"github.com/stretchr/testify/assert"
	"github.com/stretchr/testify/require"
	"go.mongodb.org/mongo-driver/bson"

	"github.com/mosinaRZ/finance-sync-backend/internal/domain/apperror"
	"github.com/mosinaRZ/finance-sync-backend/internal/domain/entity"
	"github.com/mosinaRZ/finance-sync-backend/internal/domain/repository"
)

func integrationRepo(t *testing.T) (*syncRepositoryImpl, func()) {
	t.Helper()
	uri := os.Getenv("MONGO_TEST_URI")
	if uri == "" {
		t.Skip("MONGO_TEST_URI is not set; Mongo integration tests require a replica set")
	}
	ctx, cancel := context.WithTimeout(context.Background(), 15*time.Second)
	client, err := NewClient(ctx, uri)
	cancel()
	require.NoError(t, err)
	dbName := os.Getenv("MONGO_TEST_DB")
	if dbName == "" {
		dbName = "cidna_sync_test"
	}
	db := client.Database(dbName)
	require.NoError(t, EnsureIndexes(context.Background(), db))
	require.NoError(t, db.Collection(syncRecordsCollectionName).Drop(context.Background()))
	require.NoError(t, db.Collection(syncOperationsCollectionName).Drop(context.Background()))
	require.NoError(t, db.Collection(syncRevisionCountersCollectionName).Drop(context.Background()))
	require.NoError(t, db.Collection(syncUsageCollectionName).Drop(context.Background()))
	require.NoError(t, EnsureIndexes(context.Background(), db))
	return NewSyncRepository(client, db), func() { _ = db.Drop(context.Background()); _ = Disconnect(client) }
}

func syncReq(id, device string, cursor uint64, records ...*entity.SyncRecord) repository.SyncRequest {
	return repository.SyncRequest{RequestID: id, UserID: "user-test", DeviceID: device, Cursor: repository.SyncCursor(cursor), Records: records}
}
func rec(id string, version int, ts time.Time, deleted bool, device string) *entity.SyncRecord {
	return &entity.SyncRecord{UserID: "user-test", EntityType: entity.EntityTypeTransaction, EntityID: id, Ciphertext: []byte("cipher-" + id), Nonce: []byte("nonce"), Version: version, UpdatedAt: ts, IsDeleted: deleted, DeviceID: device, EncryptionKeyVersion: 1}
}

func TestSyncRepository_OperationRecordsFromTwoDevicesAreIndependent(t *testing.T) {
	r, done := integrationRepo(t)
	defer done()
	ctx := context.Background()
	now := time.Now().UTC()
	a := rec("op-a", 1, now, false, "device-a")
	a.EntityType = entity.EntityTypeSavingGoalOperation
	b := rec("op-b", 1, now.Add(time.Nanosecond), false, "device-b")
	b.EntityType = entity.EntityTypeSavingGoalOperation
	first, err := r.Sync(ctx, syncReq("op-a-request", "device-a", 0, a))
	require.NoError(t, err)
	second, err := r.Sync(ctx, syncReq("op-b-request", "device-b", uint64(first.NextCursor), b))
	require.NoError(t, err)
	assert.Empty(t, first.Conflicts)
	assert.Empty(t, second.Conflicts)
	assert.NotEqual(t, first.ServerChanges[0].ServerRevision, second.ServerChanges[0].ServerRevision)
}

func TestSyncRepository_TwoSameTimestampsUseVersion(t *testing.T) {
	r, done := integrationRepo(t)
	defer done()
	ts := time.Unix(100, 0).UTC()
	ctx := context.Background()
	_, err := r.Sync(ctx, syncReq("a", "A", 0, rec("x", 1, ts, false, "A")))
	require.NoError(t, err)
	out, err := r.Sync(ctx, syncReq("b", "B", 0, rec("x", 1, ts, false, "B")))
	require.NoError(t, err)
	require.Len(t, out.Conflicts, 1)
	assert.Equal(t, "A", out.Conflicts[0].DeviceID)
	out, err = r.Sync(ctx, syncReq("c", "B", 0, rec("x", 2, ts, false, "B")))
	require.NoError(t, err)
	assert.Empty(t, out.Conflicts)
}

func TestSyncRepository_RetryAfterCommitIsIdempotent(t *testing.T) {
	r, done := integrationRepo(t)
	defer done()
	ctx := context.Background()
	request := syncReq("retry-1", "A", 0, rec("x", 1, time.Now().UTC(), false, "A"))
	first, err := r.Sync(ctx, request)
	require.NoError(t, err)
	second, err := r.Sync(ctx, request)
	require.NoError(t, err)
	assert.Equal(t, first.NextCursor, second.NextCursor)
	assert.Equal(t, first.HasMore, second.HasMore)
	require.Len(t, second.ServerChanges, 1)
	assert.Equal(t, first.ServerChanges[0].ServerRevision, second.ServerChanges[0].ServerRevision)
}

func TestSyncRepository_ConcurrentDuplicateRequestHasSingleEffect(t *testing.T) {
	r, done := integrationRepo(t)
	defer done()
	ctx := context.Background()
	request := syncReq("same-request", "A", 0, rec("x", 1, time.Now().UTC(), false, "A"))
	const n = 8
	results := make(chan repository.SyncResult, n)
	errs := make(chan error, n)
	var wg sync.WaitGroup
	for i := 0; i < n; i++ {
		wg.Add(1)
		go func() { defer wg.Done(); out, err := r.Sync(ctx, request); results <- out; errs <- err }()
	}
	wg.Wait()
	close(results)
	close(errs)
	for err := range errs {
		require.NoError(t, err)
	}
	var revision uint64
	for out := range results {
		require.Len(t, out.ServerChanges, 1)
		if revision == 0 {
			revision = out.ServerChanges[0].ServerRevision
		} else {
			assert.Equal(t, revision, out.ServerChanges[0].ServerRevision)
		}
	}
	count, err := r.collection.CountDocuments(ctx, bson.M{"userId": "user-test"})
	require.NoError(t, err)
	assert.Equal(t, int64(1), count)
}

func TestSyncRepository_TwoDevicesSameRecordDeterministic(t *testing.T) {
	r, done := integrationRepo(t)
	defer done()
	ts := time.Now().UTC()
	ctx := context.Background()
	_, err := r.Sync(ctx, syncReq("d1", "A", 0, rec("x", 1, ts, false, "A")))
	require.NoError(t, err)
	out, err := r.Sync(ctx, syncReq("d2", "B", 0, rec("x", 1, ts, false, "B")))
	require.NoError(t, err)
	require.Len(t, out.Conflicts, 1)
	assert.Equal(t, "A", out.Conflicts[0].DeviceID)
	out, err = r.Sync(ctx, syncReq("d3", "B", 0, rec("x", 2, ts.Add(time.Second), false, "B")))
	require.NoError(t, err)
	assert.Empty(t, out.Conflicts)
}

func TestSyncRepository_DeleteBeatsOldUpdate(t *testing.T) {
	r, done := integrationRepo(t)
	defer done()
	ctx := context.Background()
	ts := time.Now().UTC()
	_, err := r.Sync(ctx, syncReq("a", "A", 0, rec("x", 3, ts, true, "A")))
	require.NoError(t, err)
	out, err := r.Sync(ctx, syncReq("b", "B", 0, rec("x", 2, ts.Add(time.Second), false, "B")))
	require.NoError(t, err)
	require.Len(t, out.Conflicts, 1)
	assert.True(t, out.Conflicts[0].IsDeleted)
}

func TestSyncRepository_PaginationAndCursorNoSkip(t *testing.T) {
	r, done := integrationRepo(t)
	defer done()
	ctx := context.Background()
	all := make([]*entity.SyncRecord, 0, 205)
	for i := 0; i < 205; i++ {
		id := fmt.Sprintf("%08d-0000-0000-0000-000000000000", i)
		all = append(all, rec(id, 1, time.Unix(2000, int64(i)).UTC(), false, "seed"))
	}
	for batch := 0; batch < 3; batch++ {
		start, end := batch*100, (batch+1)*100
		if end > len(all) {
			end = len(all)
		}
		_, err := r.Sync(ctx, syncReq(fmt.Sprintf("push-%d", batch), "seed", 0, all[start:end]...))
		require.NoError(t, err)
	}
	cursor := uint64(0)
	seen := map[uint64]bool{}
	total := 0
	for {
		out, err := r.Sync(ctx, syncReq(fmt.Sprintf("pull-%d", cursor), "reader", cursor))
		require.NoError(t, err)
		for _, x := range out.ServerChanges {
			require.False(t, seen[x.ServerRevision])
			seen[x.ServerRevision] = true
			total++
		}
		if !out.HasMore {
			break
		}
		require.Greater(t, uint64(out.NextCursor), cursor)
		cursor = uint64(out.NextCursor)
	}
	assert.Equal(t, 205, total)
	assert.Len(t, seen, 205)
}

func TestSyncRepository_SameCursorCanBeRetriedAfterClientCrash(t *testing.T) {
	r, done := integrationRepo(t)
	defer done()
	ctx := context.Background()
	_, err := r.Sync(ctx, syncReq("seed", "A", 0, rec("x", 1, time.Now().UTC(), false, "A")))
	require.NoError(t, err)
	first, err := r.Sync(ctx, syncReq("pull-1", "B", 0))
	require.NoError(t, err)
	second, err := r.Sync(ctx, syncReq("pull-2", "B", 0))
	require.NoError(t, err)
	require.Len(t, first.ServerChanges, 1)
	require.Len(t, second.ServerChanges, 1)
	assert.Equal(t, first.ServerChanges[0].ServerRevision, second.ServerChanges[0].ServerRevision)
}

func TestSyncRepository_CancelledTransactionLeavesNoWrite(t *testing.T) {
	r, done := integrationRepo(t)
	defer done()
	ctx, cancel := context.WithCancel(context.Background())
	cancel()
	_, err := r.Sync(ctx, syncReq("cancelled", "A", 0, rec("x", 1, time.Now().UTC(), false, "A")))
	require.Error(t, err)
	count, err := r.collection.CountDocuments(context.Background(), bson.M{"userId": "user-test"})
	require.NoError(t, err)
	assert.Zero(t, count)
}

func TestSyncRepository_StaleVersionNeverResurrectsTombstone(t *testing.T) {
	r, done := integrationRepo(t)
	defer done()
	ctx := context.Background()
	ts := time.Now().UTC()
	_, err := r.Sync(ctx, syncReq("del", "A", 0, rec("x", 5, ts, true, "A")))
	require.NoError(t, err)
	out, err := r.Sync(ctx, syncReq("old", "B", 0, rec("x", 4, ts.Add(time.Hour), false, "B")))
	require.NoError(t, err)
	require.Len(t, out.Conflicts, 1)
	assert.True(t, out.Conflicts[0].IsDeleted)
}

func TestSyncRepository_RequestIDDifferentContentIsConflict(t *testing.T) {
	r, done := integrationRepo(t)
	defer done()
	ctx := context.Background()
	request := syncReq("same-id", "A", 0, rec("x", 1, time.Now().UTC(), false, "A"))
	_, err := r.Sync(ctx, request)
	require.NoError(t, err)
	request.DeviceID = "B"
	_, err = r.Sync(ctx, request)
	require.Error(t, err)
}

func TestSyncRepository_RevisionsAreScopedPerUser(t *testing.T) {
	r, done := integrationRepo(t)
	defer done()
	ctx := context.Background()
	a := syncReq("user-a-1", "A", 0, rec("a", 1, time.Now().UTC(), false, "A"))
	a.UserID = "user-a"
	b := syncReq("user-b-1", "B", 0, rec("b", 1, time.Now().UTC(), false, "B"))
	b.UserID = "user-b"
	firstA, err := r.Sync(ctx, a)
	require.NoError(t, err)
	firstB, err := r.Sync(ctx, b)
	require.NoError(t, err)
	require.Len(t, firstA.ServerChanges, 1)
	require.Len(t, firstB.ServerChanges, 1)
	assert.Equal(t, uint64(1), firstA.ServerChanges[0].ServerRevision)
	assert.Equal(t, uint64(1), firstB.ServerChanges[0].ServerRevision)
}

func TestSyncRepository_TombstoneWinsAndRemainsPullable(t *testing.T) {
	r, done := integrationRepo(t)
	defer done()
	ctx := context.Background()
	ts := time.Now().UTC()
	_, err := r.Sync(ctx, syncReq("create", "A", 0, rec("x", 1, ts, false, "A")))
	require.NoError(t, err)
	_, err = r.Sync(ctx, syncReq("delete", "A", 1, rec("x", 2, ts.Add(time.Second), true, "A")))
	require.NoError(t, err)
	out, err := r.Sync(ctx, syncReq("pull", "B", 0))
	require.NoError(t, err)
	require.Len(t, out.ServerChanges, 1)
	assert.True(t, out.ServerChanges[0].IsDeleted)
	assert.Equal(t, 2, out.ServerChanges[0].Version)
}

func TestSyncRepository_ConcurrentWritesSameRecordRemainConsistent(t *testing.T) {
	r, done := integrationRepo(t)
	defer done()
	ctx := context.Background()
	start := make(chan struct{})
	results := make(chan error, 2)
	for i, device := range []string{"A", "B"} {
		go func(i int, device string) {
			<-start
			_, err := r.Sync(ctx, syncReq(fmt.Sprintf("concurrent-%d", i), device, 0, rec("x", 1, time.Unix(500, 0).UTC(), false, device)))
			results <- err
		}(i, device)
	}
	close(start)
	err1, err2 := <-results, <-results
	require.True(t, err1 == nil || err2 == nil, "at least one concurrent write must succeed: %v / %v", err1, err2)
	count, err := r.collection.CountDocuments(ctx, bson.M{"userId": "user-test", "entityType": string(entity.EntityTypeTransaction), "entityId": "x"})
	require.NoError(t, err)
	assert.Equal(t, int64(1), count)
}

func bigRec(id string, version int, size int, device string) *entity.SyncRecord {
	r := rec(id, version, time.Now().UTC(), false, device)
	r.Ciphertext = make([]byte, size)
	r.Nonce = []byte("n")
	return r
}

func isQuota(err error) bool {
	code, ok := apperror.CodeOf(err)
	return ok && code == apperror.CodeStorageQuotaExceeded
}

func TestSyncRepository_QuotaRejectsGrowthBeyondRecordLimitAtomically(t *testing.T) {
	r, done := integrationRepo(t)
	defer done()
	r.WithQuota(repository.SyncQuota{MaxRecords: 3, MaxBytes: 0})
	ctx := context.Background()
	_, err := r.Sync(ctx, syncReq("a", "D", 0, bigRec("r1", 1, 10, "D"), bigRec("r2", 1, 10, "D")))
	require.NoError(t, err)
	// Two more would make 4 > 3: the whole request is refused and r3 must not be stored.
	_, err = r.Sync(ctx, syncReq("b", "D", 0, bigRec("r3", 1, 10, "D"), bigRec("r4", 1, 10, "D")))
	require.True(t, isQuota(err), "got %v", err)
	n, err := r.collection.CountDocuments(ctx, bson.M{"userId": "user-test"})
	require.NoError(t, err)
	assert.EqualValues(t, 2, n, "a rejected request must leave nothing behind")
	// One more fits exactly.
	_, err = r.Sync(ctx, syncReq("c", "D", 0, bigRec("r3", 1, 10, "D")))
	require.NoError(t, err)
	// Updating an existing record does not add a record.
	_, err = r.Sync(ctx, syncReq("d", "D", 0, bigRec("r1", 2, 10, "D")))
	require.NoError(t, err)
}

func TestSyncRepository_QuotaBytesAndShrinkingAlwaysAllowed(t *testing.T) {
	r, done := integrationRepo(t)
	defer done()
	r.WithQuota(repository.SyncQuota{MaxRecords: 0, MaxBytes: 100})
	ctx := context.Background()
	_, err := r.Sync(ctx, syncReq("a", "D", 0, bigRec("r1", 1, 90, "D"))) // 91 bytes with nonce
	require.NoError(t, err)
	_, err = r.Sync(ctx, syncReq("b", "D", 0, bigRec("r2", 1, 20, "D")))
	require.True(t, isQuota(err), "got %v", err)
	// Growing an existing record over the limit is refused too.
	_, err = r.Sync(ctx, syncReq("c", "D", 0, bigRec("r1", 2, 120, "D")))
	require.True(t, isQuota(err), "got %v", err)
	// A full account can always recover: shrink, then tombstone.
	_, err = r.Sync(ctx, syncReq("d", "D", 0, bigRec("r1", 2, 10, "D")))
	require.NoError(t, err)
	tomb := rec("r1", 3, time.Now().UTC(), true, "D")
	tomb.Ciphertext, tomb.Nonce = nil, nil
	_, err = r.Sync(ctx, syncReq("e", "D", 0, tomb))
	require.NoError(t, err)
	// Freed space is reusable.
	_, err = r.Sync(ctx, syncReq("f", "D", 0, bigRec("r2", 1, 80, "D")))
	require.NoError(t, err)
}

func TestSyncRepository_QuotaIsPerAccountAndSeedsFromExistingData(t *testing.T) {
	r, done := integrationRepo(t)
	defer done()
	ctx := context.Background()
	// Data written before any usage document existed (an installation upgraded in place).
	_, err := r.Sync(ctx, syncReq("a", "D", 0, bigRec("r1", 1, 50, "D"), bigRec("r2", 1, 50, "D")))
	require.NoError(t, err)
	_, err = r.db.Collection(syncUsageCollectionName).DeleteMany(ctx, bson.M{})
	require.NoError(t, err)

	r.WithQuota(repository.SyncQuota{MaxRecords: 2, MaxBytes: 0})
	_, err = r.Sync(ctx, syncReq("b", "D", 0, bigRec("r3", 1, 1, "D")))
	require.True(t, isQuota(err), "usage must be seeded from stored records, got %v", err)

	// Another account is unaffected.
	other := syncReq("c", "D", 0, bigRec("r1", 1, 1, "D"))
	other.UserID = "someone-else"
	other.Records[0].UserID = "someone-else"
	_, err = r.Sync(ctx, other)
	require.NoError(t, err)
}

func TestSyncRepository_ReplayLogIsBoundedPerAccount(t *testing.T) {
	r, done := integrationRepo(t)
	defer done()
	ctx := context.Background()
	var last repository.SyncRequest
	for i := 0; i < maxRetainedSyncOperationsPerUser+9; i++ {
		last = syncReq(fmt.Sprintf("req-%d", i), "D", 0, rec(fmt.Sprintf("r-%d", i), 1, time.Unix(100, 0).UTC(), false, "D"))
		_, err := r.Sync(ctx, last)
		require.NoError(t, err)
	}
	n, err := r.db.Collection(syncOperationsCollectionName).CountDocuments(ctx, bson.M{"userId": "user-test"})
	require.NoError(t, err)
	assert.EqualValues(t, maxRetainedSyncOperationsPerUser, n)
	// The newest request is still replayable.
	_, err = r.Sync(ctx, last)
	require.NoError(t, err)
}

func TestRehashPhonesRecomputesHashesIdempotently(t *testing.T) {
	r, done := integrationRepo(t)
	defer done()
	ctx := context.Background()
	users := r.db.Collection(usersCollectionName)
	require.NoError(t, users.Drop(ctx))
	_, err := users.InsertMany(ctx, []interface{}{
		bson.M{"phoneNumber": "+989121111111", "phoneHash": "old-1"},
		bson.M{"phoneNumber": "+989122222222", "phoneHash": "new:+989122222222"},
		bson.M{"phoneHash": "no-phone"},
	})
	require.NoError(t, err)
	hash := func(p string) string { return "new:" + p }

	dry, err := RehashPhones(ctx, r.db, hash, true)
	require.NoError(t, err)
	assert.EqualValues(t, RehashPhonesReport{Scanned: 2, Updated: 1, Unchanged: 1, NoPhone: 1}, dry)
	n, _ := users.CountDocuments(ctx, bson.M{"phoneHash": "old-1"})
	assert.EqualValues(t, 1, n, "dry run must not write")

	rep, err := RehashPhones(ctx, r.db, hash, false)
	require.NoError(t, err)
	assert.EqualValues(t, 1, rep.Updated)
	n, _ = users.CountDocuments(ctx, bson.M{"phoneHash": "new:+989121111111"})
	assert.EqualValues(t, 1, n)
	again, err := RehashPhones(ctx, r.db, hash, false)
	require.NoError(t, err)
	assert.EqualValues(t, 0, again.Updated, "second run is a no-op")
	require.NoError(t, users.Drop(ctx))
}

func TestSyncRepository_EditFromAnOlderBaseIsAConflictDespiteAHigherVersion(t *testing.T) {
	r, done := integrationRepo(t)
	defer done()
	ctx := context.Background()
	now := time.Now().UTC()
	base := func(rev uint64, record *entity.SyncRecord) *entity.SyncRecord {
		record.BaseRevision = &rev
		return record
	}
	created, err := r.Sync(ctx, syncReq("1", "A", 0, base(0, rec("x", 1, now, false, "A"))))
	require.NoError(t, err)
	first := created.Accepted[0].ServerRevision
	byA, err := r.Sync(ctx, syncReq("2", "A", 0, base(first, rec("x", 2, now.Add(time.Second), false, "A"))))
	require.NoError(t, err)
	require.Empty(t, byA.Conflicts)

	// B edited twice offline on top of the first revision: higher version, stale base.
	byB, err := r.Sync(ctx, syncReq("3", "B", 0, base(first, rec("x", 3, now.Add(2*time.Second), false, "B"))))
	require.NoError(t, err)
	require.Len(t, byB.Conflicts, 1)
	assert.Equal(t, "A", byB.Conflicts[0].DeviceID)

	// A itself may retry with the old base after losing a response.
	retry, err := r.Sync(ctx, syncReq("4", "A", 0, base(first, rec("x", 3, now.Add(3*time.Second), false, "A"))))
	require.NoError(t, err)
	assert.Empty(t, retry.Conflicts)
}
