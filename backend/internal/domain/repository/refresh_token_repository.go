package repository

import (
	"context"

	"github.com/mosinaRZ/finance-sync-backend/internal/domain/entity"
)

type RefreshTokenRepository interface {
	Create(ctx context.Context, token *entity.RefreshToken) error
	FindByHash(ctx context.Context, hash string) (*entity.RefreshToken, error)
	Revoke(ctx context.Context, hash string) error
	RevokeAllForUser(ctx context.Context, userID string) error
	RevokeByUserAndDevice(ctx context.Context, userID, deviceID string) error
}

// RefreshGraceRepository lets a client whose rotation response was lost try once more.
type RefreshGraceRepository interface {
	// LinkSuccessor records which token replaced a rotated one.
	LinkSuccessor(ctx context.Context, oldHash, successorHash string) error
	// TakeGrace atomically claims the one retry of oldHash and revokes its successor. It
	// returns false if the retry was already claimed or the successor was already used.
	TakeGrace(ctx context.Context, oldHash, successorHash string) (bool, error)
}
