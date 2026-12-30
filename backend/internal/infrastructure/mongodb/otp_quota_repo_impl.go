package mongodb

import (
	"context"
	"errors"
	"time"

	"go.mongodb.org/mongo-driver/bson"
	"go.mongodb.org/mongo-driver/mongo"
	"go.mongodb.org/mongo-driver/mongo/options"

	"github.com/mosinaRZ/finance-sync-backend/internal/domain/apperror"
	"github.com/mosinaRZ/finance-sync-backend/internal/domain/repository"
)

// otpQuotaCollectionName holds, per phone, the send times of the last 24 hours (a sliding window)
// and, for the whole service, one counter per clock hour and day. Documents expire by themselves.
const otpQuotaCollectionName = "otp_send_quota"

type otpQuotaRepo struct{ c *mongo.Collection }

func NewOTPQuotaRepository(db *mongo.Database) *otpQuotaRepo {
	return &otpQuotaRepo{c: db.Collection(otpQuotaCollectionName)}
}

func (r *otpQuotaRepo) Reserve(ctx context.Context, destinationHash string, now time.Time, l repository.OTPSendLimits) (repository.OTPQuotaResult, error) {
	now = now.UTC().Truncate(time.Millisecond)
	phoneID := "phone:" + destinationHash
	wait, err := r.reservePhone(ctx, phoneID, now, l)
	if err != nil || wait > 0 {
		return repository.OTPQuotaResult{RetryAfter: wait}, err
	}
	hour := now.Truncate(time.Hour)
	day := now.Truncate(24 * time.Hour)
	hourID := "global:h:" + hour.Format("2006010215")
	ok, err := r.increment(ctx, hourID, l.GlobalHourly, hour.Add(2*time.Hour))
	if err != nil {
		return repository.OTPQuotaResult{}, err
	}
	refused := repository.OTPQuotaResult{Global: true, RetryAfter: hour.Add(time.Hour).Sub(now)}
	if ok {
		ok, err = r.increment(ctx, "global:d:"+day.Format("20060102"), l.GlobalDaily, day.Add(48*time.Hour))
		if err != nil {
			return repository.OTPQuotaResult{}, err
		}
		if ok {
			return repository.OTPQuotaResult{Allowed: true}, nil
		}
		refused.RetryAfter = day.Add(24 * time.Hour).Sub(now)
		if _, err := r.c.UpdateOne(ctx, bson.M{"_id": hourID}, bson.M{"$inc": bson.M{"n": -1}}); err != nil {
			return repository.OTPQuotaResult{}, apperror.ErrInternal("failed to release SMS quota", err)
		}
	}
	// Nothing was sent, so the number must not lose part of its allowance.
	if _, err := r.c.UpdateOne(ctx, bson.M{"_id": phoneID}, bson.M{"$pull": bson.M{"sent": now}}); err != nil {
		return repository.OTPQuotaResult{}, apperror.ErrInternal("failed to release SMS quota", err)
	}
	return refused, nil
}

// reservePhone appends now to the number's window if both limits allow it, in one atomic update.
// It returns zero on success, otherwise how long until a slot frees up.
func (r *otpQuotaRepo) reservePhone(ctx context.Context, id string, now time.Time, l repository.OTPSendLimits) (time.Duration, error) {
	recent := func(window time.Duration) bson.M {
		return bson.M{"$filter": bson.M{"input": bson.M{"$ifNull": bson.A{"$sent", bson.A{}}}, "cond": bson.M{"$gt": bson.A{"$$this", now.Add(-window)}}}}
	}
	conditions := bson.A{}
	if l.PhoneHourly > 0 {
		conditions = append(conditions, bson.M{"$lt": bson.A{bson.M{"$size": recent(time.Hour)}, l.PhoneHourly}})
	}
	if l.PhoneDaily > 0 {
		conditions = append(conditions, bson.M{"$lt": bson.A{bson.M{"$size": recent(24 * time.Hour)}, l.PhoneDaily}})
	}
	var allowed any = true
	if len(conditions) > 0 {
		allowed = bson.M{"$and": conditions}
	}
	update := mongo.Pipeline{{{Key: "$set", Value: bson.M{
		"sent":     bson.M{"$cond": bson.A{allowed, bson.M{"$concatArrays": bson.A{recent(24 * time.Hour), bson.A{now}}}, recent(24 * time.Hour)}},
		"allowed":  allowed,
		"expireAt": now.Add(25 * time.Hour),
	}}}}
	var doc struct {
		Sent    []time.Time `bson:"sent"`
		Allowed bool        `bson:"allowed"`
	}
	opts := options.FindOneAndUpdate().SetUpsert(true).SetReturnDocument(options.After)
	err := r.c.FindOneAndUpdate(ctx, bson.M{"_id": id}, update, opts).Decode(&doc)
	if mongo.IsDuplicateKeyError(err) { // two first requests raced to insert
		err = r.c.FindOneAndUpdate(ctx, bson.M{"_id": id}, update, opts).Decode(&doc)
	}
	if err != nil {
		return 0, apperror.ErrInternal("failed to reserve SMS quota", err)
	}
	if doc.Allowed {
		return 0, nil
	}
	// The oldest send that still counts decides when the next one is possible.
	var wait time.Duration
	for window, limit := range map[time.Duration]int{time.Hour: l.PhoneHourly, 24 * time.Hour: l.PhoneDaily} {
		var inside []time.Time
		for _, t := range doc.Sent {
			if t.After(now.Add(-window)) {
				inside = append(inside, t)
			}
		}
		if limit > 0 && len(inside) >= limit {
			if d := inside[len(inside)-limit].Add(window).Sub(now); d > wait {
				wait = d
			}
		}
	}
	return max(wait, time.Second), nil
}

// increment adds one to a fixed-window counter unless it already reached limit.
func (r *otpQuotaRepo) increment(ctx context.Context, id string, limit int, expireAt time.Time) (bool, error) {
	filter := bson.M{"_id": id}
	if limit > 0 {
		filter["n"] = bson.M{"$lt": limit}
	}
	update := bson.M{"$inc": bson.M{"n": 1}, "$setOnInsert": bson.M{"expireAt": expireAt}}
	for attempt := 0; ; attempt++ {
		_, err := r.c.UpdateOne(ctx, filter, update, options.Update().SetUpsert(true))
		if err == nil {
			return true, nil
		}
		// The upsert of a full counter collides with the existing document. One retry covers
		// two first requests racing to insert.
		if !mongo.IsDuplicateKeyError(err) {
			return false, apperror.ErrInternal("failed to count SMS sends", err)
		}
		if attempt > 0 {
			full := r.c.FindOne(ctx, filter).Err()
			if errors.Is(full, mongo.ErrNoDocuments) {
				return false, nil
			}
			if full != nil {
				return false, apperror.ErrInternal("failed to count SMS sends", full)
			}
		}
		if attempt > 2 {
			return false, nil
		}
	}
}

var _ repository.OTPQuotaRepository = (*otpQuotaRepo)(nil)
