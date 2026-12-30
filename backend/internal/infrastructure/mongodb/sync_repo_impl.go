package mongodb

import (
	"context"
	"crypto/sha256"
	"encoding/binary"
	"errors"
	"fmt"
	"time"

	"go.mongodb.org/mongo-driver/bson"
	"go.mongodb.org/mongo-driver/mongo"
	"go.mongodb.org/mongo-driver/mongo/options"
	"go.mongodb.org/mongo-driver/mongo/readpref"

	"github.com/mosinaRZ/finance-sync-backend/internal/domain/apperror"
	"github.com/mosinaRZ/finance-sync-backend/internal/domain/entity"
	"github.com/mosinaRZ/finance-sync-backend/internal/domain/repository"
	"github.com/mosinaRZ/finance-sync-backend/internal/infrastructure/mongodb/models"
)

const (
	syncRecordsCollectionName          = "sync_records"
	syncOperationsCollectionName       = "sync_operations"
	syncRevisionCountersCollectionName = "sync_revision_counters"
	// syncUsageCollectionName holds one {_id: userId, records, bytes} document per account: the
	// running totals the storage quota is enforced against, maintained inside the sync transaction.
	syncUsageCollectionName = "sync_usage"
	// maxRetainedSyncOperationsPerUser bounds the replay log of one account.
	maxRetainedSyncOperationsPerUser = 32
	// Revisions are allocated per user. This prevents unrelated users from
	// contending on one global counter and keeps cursors scoped to a user.
	maxPullBatchSize    = 100
	maxPullPayloadBytes = 4 * 1024 * 1024
)

type syncRepositoryImpl struct {
	client     *mongo.Client
	db         *mongo.Database
	collection *mongo.Collection
	quota      repository.SyncQuota
}

// NewSyncRepository returns a repository enforcing repository.DefaultSyncQuota per account.
func NewSyncRepository(client *mongo.Client, db *mongo.Database) *syncRepositoryImpl {
	return &syncRepositoryImpl{client: client, db: db, collection: db.Collection(syncRecordsCollectionName), quota: repository.DefaultSyncQuota()}
}

// WithQuota replaces the per-account storage quota (zero fields disable that limit).
func (r *syncRepositoryImpl) WithQuota(q repository.SyncQuota) *syncRepositoryImpl {
	r.quota = q
	return r
}

func (r *syncRepositoryImpl) Sync(ctx context.Context, req repository.SyncRequest) (repository.SyncResult, error) {
	if err := validateSyncRequest(req); err != nil {
		return repository.SyncResult{}, apperror.ErrValidation(err.Error())
	}
	ctx, cancel := context.WithTimeout(ctx, 30*time.Second)
	defer cancel()
	session, err := r.client.StartSession()
	if err != nil {
		return repository.SyncResult{}, apperror.ErrInternal("failed to start sync session", err)
	}
	defer session.EndSession(ctx)

	var result repository.SyncResult
	_, err = session.WithTransaction(ctx, func(sc mongo.SessionContext) (interface{}, error) {
		accepted, conflicts, err := r.applyOnce(sc, req)
		if err != nil {
			return nil, err
		}
		pulled, next, more, err := r.pullPage(sc, req.UserID, req.Cursor)
		if err != nil {
			return nil, err
		}
		result = repository.SyncResult{Accepted: accepted, ServerChanges: pulled, Conflicts: conflicts, NextCursor: next, HasMore: more}
		if more {
			// Lets the app show how much of a large restore is left.
			result.Remaining, err = r.collection.CountDocuments(sc, bson.M{"userId": req.UserID, "serverRevision": bson.M{"$gt": int64(next)}})
			if err != nil {
				return nil, apperror.ErrInternal("failed to count remaining changes", err)
			}
		}
		return nil, nil
	}, options.Transaction().SetReadPreference(readpref.Primary()))
	if err != nil {
		var ae *apperror.AppError
		if errors.As(err, &ae) {
			return repository.SyncResult{}, err
		}
		return repository.SyncResult{}, apperror.ErrInternal("sync transaction failed", err)
	}
	return result, nil
}

// applyOnce writes the request's changes unless an earlier attempt with the same request id
// already did; then it returns that attempt's verdict. A pure pull changes nothing and leaves no
// trace.
func (r *syncRepositoryImpl) applyOnce(sc mongo.SessionContext, req repository.SyncRequest) ([]repository.SyncAck, []*entity.SyncRecord, error) {
	if len(req.Records) == 0 {
		return nil, nil, nil
	}
	ops := r.db.Collection(syncOperationsCollectionName)
	fingerprint := syncRequestFingerprint(req)
	var op syncOperationModel
	err := ops.FindOne(sc, bson.M{"userId": req.UserID, "requestId": req.RequestID}).Decode(&op)
	if err == nil {
		if op.Fingerprint != fingerprint {
			return nil, nil, apperror.ErrConflict("sync request id was already used with different content")
		}
		return r.replay(sc, req.UserID, &op)
	}
	if !errors.Is(err, mongo.ErrNoDocuments) {
		return nil, nil, apperror.ErrInternal("failed to read sync operation", err)
	}
	accepted, conflicts, err := r.applyRecords(sc, req)
	if err != nil {
		return nil, nil, err
	}
	op = syncOperationModel{UserID: req.UserID, RequestID: req.RequestID, Fingerprint: fingerprint, Accepted: toAckModels(accepted), CreatedAt: time.Now().UTC()}
	for _, c := range conflicts {
		op.Conflicts = append(op.Conflicts, syncRecordRef{EntityType: string(c.EntityType), EntityID: c.EntityID})
	}
	if _, err = ops.InsertOne(sc, op); err != nil {
		return nil, nil, apperror.ErrInternal("failed to record sync operation", err)
	}
	return accepted, conflicts, r.trimOperations(sc, req.UserID)
}

func (r *syncRepositoryImpl) replay(sc mongo.SessionContext, userID string, op *syncOperationModel) ([]repository.SyncAck, []*entity.SyncRecord, error) {
	accepted := make([]repository.SyncAck, 0, len(op.Accepted))
	for _, a := range op.Accepted {
		accepted = append(accepted, repository.SyncAck{EntityType: entity.EntityType(a.EntityType), EntityID: a.EntityID, Version: a.Version, ServerRevision: uint64(a.ServerRevision)})
	}
	conflicts := make([]*entity.SyncRecord, 0, len(op.Conflicts))
	for _, ref := range op.Conflicts {
		current, err := r.findExisting(sc, userID, entity.EntityType(ref.EntityType), ref.EntityID)
		if err != nil {
			return nil, nil, err
		}
		if current != nil {
			conflicts = append(conflicts, current.ToEntity())
		}
	}
	return accepted, conflicts, nil
}

// syncRequestFingerprint identifies the logical content of a request. Ciphertext and nonce are
// left out on purpose: a retry encrypts the same record again with a fresh nonce. The cursor is
// left out because the page is read again anyway.
func syncRequestFingerprint(req repository.SyncRequest) string {
	h := sha256.New()
	writeString := func(v string) {
		var b [8]byte
		binary.BigEndian.PutUint64(b[:], uint64(len(v)))
		h.Write(b[:])
		h.Write([]byte(v))
	}
	writeInt := func(v int64) {
		var b [8]byte
		binary.BigEndian.PutUint64(b[:], uint64(v))
		h.Write(b[:])
	}
	writeString(req.UserID)
	writeString(req.DeviceID)
	writeString(req.RequestID)
	for _, r := range req.Records {
		writeString(string(r.EntityType))
		writeString(r.EntityID)
		writeInt(int64(r.EncryptionKeyVersion))
		writeInt(int64(r.Version))
		writeInt(r.UpdatedAt.UnixMilli())
		if r.IsDeleted {
			writeInt(1)
		} else {
			writeInt(0)
		}
	}
	return fmt.Sprintf("v2:%x", h.Sum(nil))
}

func validateSyncRequest(req repository.SyncRequest) error {
	if req.UserID == "" || req.RequestID == "" || req.DeviceID == "" {
		return fmt.Errorf("sync identity is required")
	}
	if len(req.Records) > 100 {
		return fmt.Errorf("too many sync changes")
	}
	seen := make(map[string]struct{}, len(req.Records))
	for _, rec := range req.Records {
		if rec == nil {
			return fmt.Errorf("sync record is required")
		}
		if err := rec.Validate(); err != nil {
			return err
		}
		key := string(rec.EntityType) + "\x00" + rec.EntityID
		if _, ok := seen[key]; ok {
			return fmt.Errorf("duplicate record identity in request")
		}
		seen[key] = struct{}{}
	}
	return nil
}

func (r *syncRepositoryImpl) applyRecords(ctx mongo.SessionContext, req repository.SyncRequest) ([]repository.SyncAck, []*entity.SyncRecord, error) {
	if len(req.Records) == 0 {
		return nil, nil, nil
	}
	accepted := make([]repository.SyncAck, 0, len(req.Records))
	conflicts := make([]*entity.SyncRecord, 0)
	toWrite := make([]*entity.SyncRecord, 0, len(req.Records))
	// Net growth of the account's stored data caused by toWrite (see reserveStorage).
	var deltaRecords, deltaBytes int64
	for _, original := range req.Records {
		// Work on a copy: the caller's request must never be mutated (it can be
		// shared across goroutines or replayed when a transaction is retried).
		copied := *original
		incoming := &copied
		// The authenticated request user is authoritative. Never trust the
		// user ID embedded in client-provided record payloads.
		incoming.UserID = req.UserID
		existing, err := r.findExisting(ctx, req.UserID, incoming.EntityType, incoming.EntityID)
		if err != nil {
			return nil, nil, err
		}
		if existing == nil {
			toWrite = append(toWrite, incoming)
			deltaRecords++
			deltaBytes += recordBytes(incoming.Ciphertext, incoming.Nonce)
			continue
		}
		switch {
		case staleBase(existing, incoming) && !samePayload(existing, incoming):
			// Edited from an older state than the stored one: accepting it would silently
			// discard the other device's edit, even though the version counter is higher.
			conflicts = append(conflicts, existing.ToEntity())
		case incoming.Version > existing.Version:
			toWrite = append(toWrite, incoming)
			deltaBytes += recordBytes(incoming.Ciphertext, incoming.Nonce) - recordBytes(existing.Ciphertext, existing.Nonce)
		case incoming.Version < existing.Version:
			conflicts = append(conflicts, existing.ToEntity())
		case samePayload(existing, incoming):
			// Exact replay of the same logical version: idempotent no-op, still acknowledged.
			accepted = append(accepted, ackOf(incoming, uint64(existing.ServerRevision)))
		default:
			conflicts = append(conflicts, existing.ToEntity())
		}
	}
	if len(toWrite) == 0 {
		return accepted, conflicts, nil
	}
	// Enforce the storage quota before anything is written. The whole request is rejected if it
	// would push the account over a limit; the transaction rolls back, so nothing is half-applied.
	if err := r.reserveStorage(ctx, req.UserID, deltaRecords, deltaBytes); err != nil {
		return nil, nil, err
	}

	start, err := r.allocateRevisions(ctx, req.UserID, len(toWrite))
	if err != nil {
		return nil, nil, err
	}
	writes := make([]mongo.WriteModel, 0, len(toWrite))
	for i, rec := range toWrite {
		rec.ServerRevision = start + uint64(i)
		model, err := models.FromEntity(rec)
		if err != nil {
			return nil, nil, apperror.ErrInternal("invalid sync record", err)
		}
		filter := bson.M{"userId": model.UserID, "entityType": model.EntityType, "entityId": model.EntityID}
		update := bson.M{"$set": bson.M{"ciphertext": model.Ciphertext, "nonce": model.Nonce, "version": model.Version, "updatedAt": model.UpdatedAt, "isDeleted": model.IsDeleted, "deviceId": model.DeviceID, "serverRevision": model.ServerRevision, "encryptionKeyVersion": model.EncryptionKeyVersion}, "$setOnInsert": bson.M{"userId": model.UserID, "entityType": model.EntityType, "entityId": model.EntityID}}
		accepted = append(accepted, ackOf(rec, rec.ServerRevision))
		writes = append(writes, mongo.NewUpdateOneModel().SetFilter(filter).SetUpdate(update).SetUpsert(true))
	}
	if _, err := r.collection.BulkWrite(ctx, writes, options.BulkWrite().SetOrdered(true)); err != nil {
		return nil, nil, apperror.ErrInternal("failed to write sync records", err)
	}
	return accepted, conflicts, nil
}

// recordBytes is what a record counts against the byte quota: its ciphertext and nonce.
func recordBytes(ciphertext, nonce []byte) int64 { return int64(len(ciphertext)) + int64(len(nonce)) }

// reserveStorage adds a request's net growth (deltaRecords, deltaBytes) to the account's usage
// totals, or fails with a quota error if that would exceed a limit. It runs inside the sync
// transaction, so the check and the write it protects are atomic and a rejected request leaves
// no trace.
//
// A request that does not grow a total is always accepted for that total: this is what lets an
// account that is full (or was over a newly introduced limit) delete or shrink data to recover.
func (r *syncRepositoryImpl) reserveStorage(ctx mongo.SessionContext, userID string, deltaRecords, deltaBytes int64) error {
	if deltaRecords == 0 && deltaBytes == 0 {
		return nil
	}
	if err := r.ensureUsage(ctx, userID); err != nil {
		return err
	}
	filter := bson.M{"_id": userID}
	if deltaRecords > 0 && r.quota.MaxRecords > 0 {
		filter["records"] = bson.M{"$lte": r.quota.MaxRecords - deltaRecords}
	}
	if deltaBytes > 0 && r.quota.MaxBytes > 0 {
		filter["bytes"] = bson.M{"$lte": r.quota.MaxBytes - deltaBytes}
	}
	res, err := r.db.Collection(syncUsageCollectionName).UpdateOne(ctx, filter, bson.M{"$inc": bson.M{"records": deltaRecords, "bytes": deltaBytes}})
	if err != nil {
		return apperror.ErrInternal("failed to update storage usage", err)
	}
	if res.MatchedCount == 0 {
		return apperror.ErrStorageQuotaExceeded("storage quota exceeded for this account")
	}
	return nil
}

// ensureUsage creates the account's usage document on first use. Installations that already hold
// records are seeded from what is actually stored, inside the same transaction, so no migration
// step is needed (the same approach as the lazily seeded revision counters).
func (r *syncRepositoryImpl) ensureUsage(ctx mongo.SessionContext, userID string) error {
	usage := r.db.Collection(syncUsageCollectionName)
	err := usage.FindOne(ctx, bson.M{"_id": userID}, options.FindOne().SetProjection(bson.M{"_id": 1})).Err()
	if err == nil {
		return nil
	}
	if !errors.Is(err, mongo.ErrNoDocuments) {
		return apperror.ErrInternal("failed to read storage usage", err)
	}
	cur, err := r.collection.Aggregate(ctx, mongo.Pipeline{
		{{Key: "$match", Value: bson.M{"userId": userID}}},
		{{Key: "$group", Value: bson.M{
			"_id":     nil,
			"records": bson.M{"$sum": 1},
			"bytes": bson.M{"$sum": bson.M{"$add": bson.A{
				bson.M{"$ifNull": bson.A{bson.M{"$binarySize": "$ciphertext"}, 0}},
				bson.M{"$ifNull": bson.A{bson.M{"$binarySize": "$nonce"}, 0}},
			}}},
		}}},
	})
	if err != nil {
		return apperror.ErrInternal("failed to measure storage usage", err)
	}
	defer cur.Close(ctx)
	var totals struct {
		Records int64 `bson:"records"`
		Bytes   int64 `bson:"bytes"`
	}
	if cur.Next(ctx) {
		if err := cur.Decode(&totals); err != nil {
			return apperror.ErrInternal("failed to decode storage usage", err)
		}
	}
	if err := cur.Err(); err != nil {
		return apperror.ErrInternal("failed to measure storage usage", err)
	}
	if _, err := usage.UpdateOne(ctx, bson.M{"_id": userID}, bson.M{"$setOnInsert": bson.M{"records": totals.Records, "bytes": totals.Bytes}}, options.Update().SetUpsert(true)); err != nil {
		return apperror.ErrInternal("failed to initialise storage usage", err)
	}
	return nil
}

// trimOperations keeps only the newest maxRetainedSyncOperationsPerUser replay entries of the
// account. A request whose entry was trimmed and is retried is simply applied again, which is
// idempotent for records (same version and payload is a no-op), so only very old replays lose
// their cached answer.
func (r *syncRepositoryImpl) trimOperations(ctx mongo.SessionContext, userID string) error {
	ops := r.db.Collection(syncOperationsCollectionName)
	cur, err := ops.Find(ctx, bson.M{"userId": userID}, options.Find().
		SetSort(bson.D{{Key: "createdAt", Value: -1}, {Key: "_id", Value: -1}}).
		SetSkip(maxRetainedSyncOperationsPerUser).
		SetProjection(bson.M{"_id": 1}))
	if err != nil {
		return apperror.ErrInternal("failed to list sync operations", err)
	}
	defer cur.Close(ctx)
	var stale bson.A
	for cur.Next(ctx) {
		var doc struct {
			ID interface{} `bson:"_id"`
		}
		if err := cur.Decode(&doc); err != nil {
			return apperror.ErrInternal("failed to decode sync operation", err)
		}
		stale = append(stale, doc.ID)
	}
	if err := cur.Err(); err != nil {
		return apperror.ErrInternal("failed to list sync operations", err)
	}
	if len(stale) == 0 {
		return nil
	}
	if _, err := ops.DeleteMany(ctx, bson.M{"_id": bson.M{"$in": stale}}); err != nil {
		return apperror.ErrInternal("failed to trim sync operations", err)
	}
	return nil
}

func (r *syncRepositoryImpl) findExisting(ctx mongo.SessionContext, userID string, typ entity.EntityType, id string) (*models.SyncRecordModel, error) {
	var m models.SyncRecordModel
	err := r.collection.FindOne(ctx, bson.M{"userId": userID, "entityType": string(typ), "entityId": id}).Decode(&m)
	if errors.Is(err, mongo.ErrNoDocuments) {
		return nil, nil
	}
	if err != nil {
		return nil, apperror.ErrInternal("failed to read sync record", err)
	}
	return &m, nil
}

// staleBase reports whether another device wrote the record after the state the incoming edit
// started from. The same device is exempt: its earlier write may have committed although the
// response never reached it.
func staleBase(existing *models.SyncRecordModel, incoming *entity.SyncRecord) bool {
	return incoming.BaseRevision != nil && existing.DeviceID != incoming.DeviceID &&
		uint64(existing.ServerRevision) != *incoming.BaseRevision
}

func samePayload(existing *models.SyncRecordModel, incoming *entity.SyncRecord) bool {
	return existing.IsDeleted == incoming.IsDeleted && existing.UpdatedAt.Equal(incoming.UpdatedAt) && existing.DeviceID == incoming.DeviceID && existing.EncryptionKeyVersion == incoming.EncryptionKeyVersion && string(existing.Ciphertext) == string(incoming.Ciphertext) && string(existing.Nonce) == string(incoming.Nonce)
}

func (r *syncRepositoryImpl) allocateRevisions(ctx mongo.SessionContext, userID string, n int) (uint64, error) {
	if userID == "" || n <= 0 {
		return 0, apperror.ErrValidation("invalid sync revision allocation")
	}
	var doc struct {
		Value int64 `bson:"value"`
	}
	counter := r.db.Collection(syncRevisionCountersCollectionName)
	// Existing installations may already contain records written by the former
	// global counter. Seed the per-user counter lazily from that user's highest
	// revision; this is deliberately done inside the normal sync transaction and
	// does not require a database migration or a Room schema change.
	var maxExisting struct {
		ServerRevision int64 `bson:"serverRevision"`
	}
	if err := r.collection.FindOne(ctx, bson.M{"userId": userID}, options.FindOne().SetSort(bson.D{{Key: "serverRevision", Value: -1}}).SetProjection(bson.M{"serverRevision": 1})).Decode(&maxExisting); err != nil && !errors.Is(err, mongo.ErrNoDocuments) {
		return 0, apperror.ErrInternal("failed to inspect sync revision state", err)
	}
	filter := bson.M{"_id": userID}
	update := mongo.Pipeline{{{Key: "$set", Value: bson.M{"value": bson.M{"$add": bson.A{bson.M{"$max": bson.A{bson.M{"$ifNull": bson.A{"$value", 0}}, maxExisting.ServerRevision}}, int64(n)}}}}}}
	err := counter.FindOneAndUpdate(ctx, filter, update, options.FindOneAndUpdate().SetUpsert(true).SetReturnDocument(options.After)).Decode(&doc)
	if err != nil {
		return 0, apperror.ErrInternal("failed to allocate sync revisions", err)
	}
	if doc.Value < int64(n) {
		return 0, apperror.ErrInternal("invalid sync revision counter")
	}
	return uint64(doc.Value-int64(n)) + 1, nil
}

func (r *syncRepositoryImpl) pullPage(ctx mongo.SessionContext, userID string, cursor repository.SyncCursor) ([]*entity.SyncRecord, repository.SyncCursor, bool, error) {
	cur, err := r.collection.Find(ctx, bson.M{"userId": userID, "serverRevision": bson.M{"$gt": int64(cursor)}}, options.Find().SetSort(bson.D{{Key: "serverRevision", Value: 1}}).SetLimit(maxPullBatchSize+1))
	if err != nil {
		return nil, cursor, false, apperror.ErrInternal("failed to query sync changes", err)
	}
	defer cur.Close(ctx)
	records := make([]*entity.SyncRecord, 0, maxPullBatchSize)
	payloadBytes := 0
	hasMore := false
	for cur.Next(ctx) {
		var m models.SyncRecordModel
		if err := cur.Decode(&m); err != nil {
			return nil, cursor, false, apperror.ErrInternal("failed to decode sync change", err)
		}
		recordBytes := len(m.Ciphertext) + len(m.Nonce)
		if len(records) >= maxPullBatchSize || (len(records) > 0 && payloadBytes+recordBytes > maxPullPayloadBytes) {
			hasMore = true
			break
		}
		records = append(records, m.ToEntity())
		payloadBytes += recordBytes
	}
	if err := cur.Err(); err != nil {
		return nil, cursor, false, apperror.ErrInternal("failed to iterate sync changes", err)
	}
	next := cursor
	if len(records) > 0 {
		next = repository.SyncCursor(records[len(records)-1].ServerRevision)
	}
	return records, next, hasMore, nil
}

func ackOf(r *entity.SyncRecord, revision uint64) repository.SyncAck {
	return repository.SyncAck{EntityType: r.EntityType, EntityID: r.EntityID, Version: r.Version, ServerRevision: revision}
}

func toAckModels(in []repository.SyncAck) []syncAckModel {
	out := make([]syncAckModel, 0, len(in))
	for _, a := range in {
		out = append(out, syncAckModel{EntityType: string(a.EntityType), EntityID: a.EntityID, Version: a.Version, ServerRevision: int64(a.ServerRevision)})
	}
	return out
}

var _ repository.SyncRepository = (*syncRepositoryImpl)(nil)
