package mongodb

import (
	"github.com/mosinaRZ/finance-sync-backend/internal/infrastructure/mongodb/models"
	"time"
)

type syncOperationModel struct {
	UserID        string                   `bson:"userId"`
	RequestID     string                   `bson:"requestId"`
	Fingerprint   string                   `bson:"fingerprint"`
	NextCursor    int64                    `bson:"nextCursor"`
	HasMore       bool                     `bson:"hasMore"`
	ServerChanges []models.SyncRecordModel `bson:"serverChanges"`
	Conflicts     []models.SyncRecordModel `bson:"conflicts"`
	Accepted      []syncAckModel           `bson:"accepted"`
	CreatedAt     time.Time                `bson:"createdAt"`
}

type syncAckModel struct {
	EntityType     string `bson:"entityType"`
	EntityID       string `bson:"entityId"`
	Version        int    `bson:"version"`
	ServerRevision int64  `bson:"serverRevision"`
}
