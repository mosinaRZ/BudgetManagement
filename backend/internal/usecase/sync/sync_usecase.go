package sync

import (
	"context"
	"errors"
	"time"

	"github.com/mosinaRZ/finance-sync-backend/internal/domain/apperror"
	"github.com/mosinaRZ/finance-sync-backend/internal/domain/entity"
	"github.com/mosinaRZ/finance-sync-backend/internal/domain/repository"
)

const MaxChangesPerRequest = 100

const (
	MaxDeviceIDLength   = 128
	MaxEntityTypeLength = 64
	MaxEntityIDLength   = 128
	// MaxCiphertextSize bounds one encrypted record. An encrypted budget entity (transaction,
	// category, goal ...) is well below 2 KiB, so 256 KiB leaves two orders of magnitude of room.
	MaxCiphertextSize        = 256 * 1024
	MaxNonceSize             = 64
	MaxRequestCiphertextSize = 4 * 1024 * 1024
)

type SyncUsecase struct {
	repo    repository.SyncRepository
	devices repository.DeviceRepository
}

func NewSyncUsecase(repo repository.SyncRepository, devices ...repository.DeviceRepository) *SyncUsecase {
	var d repository.DeviceRepository
	if len(devices) > 0 {
		d = devices[0]
	}
	return &SyncUsecase{repo: repo, devices: d}
}

func (u *SyncUsecase) Execute(ctx context.Context, userID string, req SyncInput) (SyncOutput, error) {
	if userID == "" || req.RequestID == "" || req.DeviceID == "" {
		return SyncOutput{}, apperror.ErrValidation("invalid sync identity")
	}
	if u.devices != nil {
		ok, err := u.devices.Exists(ctx, userID, req.DeviceID)
		if err != nil {
			return SyncOutput{}, err
		}
		if !ok {
			return SyncOutput{}, apperror.ErrDeviceRemoved("device is not registered")
		}
		if err := u.devices.Touch(ctx, userID, req.DeviceID); err != nil {
			return SyncOutput{}, err
		}
	}
	if req.ProtocolVersion != 1 || req.SchemaVersion != 1 {
		return SyncOutput{}, apperror.ErrValidation("unsupported sync protocol or schema version")
	}
	if len(req.Changes) > MaxChangesPerRequest {
		return SyncOutput{}, apperror.ErrValidation("too many sync changes")
	}
	if len(req.DeviceID) > MaxDeviceIDLength || len(req.RequestID) > 128 {
		return SyncOutput{}, apperror.ErrValidation("sync identifier is too long")
	}

	records := make([]*entity.SyncRecord, 0, len(req.Changes))
	totalCiphertextSize := 0
	rejected := make([]SyncRejection, 0)
	for _, change := range req.Changes {
		reject := func(code string) {
			rejected = append(rejected, SyncRejection{EntityType: change.EntityType, EntityID: change.EntityID, Code: code})
		}
		// The total is a property of the request; everything else concerns one record only.
		totalCiphertextSize += len(change.Ciphertext) + len(change.Nonce)
		if totalCiphertextSize > MaxRequestCiphertextSize {
			return SyncOutput{}, apperror.ErrValidation("sync request exceeds size limits")
		}
		if len(change.EntityType) > MaxEntityTypeLength || len(change.EntityID) > MaxEntityIDLength ||
			len(change.Ciphertext) > MaxCiphertextSize || len(change.Nonce) > MaxNonceSize {
			reject("TOO_LARGE")
			continue
		}
		rec := &entity.SyncRecord{UserID: userID, EntityType: entity.EntityType(change.EntityType), EntityID: change.EntityID, Ciphertext: append([]byte(nil), change.Ciphertext...), Nonce: append([]byte(nil), change.Nonce...), Version: change.Version, IsDeleted: change.IsDeleted, UpdatedAt: change.UpdatedAt, DeviceID: req.DeviceID, EncryptionKeyVersion: change.EncryptionKeyVersion, BaseRevision: change.BaseRevision}
		if err := rec.Validate(); err != nil {
			reject("INVALID_RECORD")
			continue
		}
		records = append(records, rec)
	}
	result, err := u.repo.Sync(ctx, repository.SyncRequest{RequestID: req.RequestID, UserID: userID, DeviceID: req.DeviceID, Cursor: repository.SyncCursor(req.Cursor), Records: records})
	if err != nil {
		var appErr *apperror.AppError
		if errors.As(err, &appErr) {
			return SyncOutput{}, err
		}
		return SyncOutput{}, apperror.ErrInternal("failed to synchronize records", err)
	}

	out := SyncOutput{Rejected: rejected, ServerChanges: make([]SyncChange, 0, len(result.ServerChanges)), Conflicts: make([]SyncChange, 0, len(result.Conflicts)), NextCursor: uint64(result.NextCursor), HasMore: result.HasMore, Remaining: result.Remaining, SyncedAt: time.Now().UTC()}
	out.Accepted = make([]SyncAck, 0, len(result.Accepted))
	for _, a := range result.Accepted {
		out.Accepted = append(out.Accepted, SyncAck{EntityType: string(a.EntityType), EntityID: a.EntityID, Version: a.Version, ServerRevision: a.ServerRevision})
	}
	for _, r := range result.ServerChanges {
		out.ServerChanges = append(out.ServerChanges, mapEntityToChange(r))
	}
	for _, r := range result.Conflicts {
		out.Conflicts = append(out.Conflicts, mapEntityToChange(r))
	}
	return out, nil
}

func mapEntityToChange(e *entity.SyncRecord) SyncChange {
	return SyncChange{EntityType: string(e.EntityType), EntityID: e.EntityID, Ciphertext: append([]byte(nil), e.Ciphertext...), Nonce: append([]byte(nil), e.Nonce...), Version: e.Version, IsDeleted: e.IsDeleted, UpdatedAt: e.UpdatedAt, ServerRevision: e.ServerRevision, EncryptionKeyVersion: e.EncryptionKeyVersion}
}
