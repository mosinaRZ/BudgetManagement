package mongodb

import "time"

// syncOperationModel is the replay entry of one request that uploaded changes. It holds only what
// cannot be recomputed: which changes were accepted and which records conflicted. The pulled page
// is read again on replay, so an entry is a few kilobytes instead of up to 4 MiB.
//
// Entries written before this format carried whole pages; they expire through the TTL index.
type syncOperationModel struct {
	UserID      string          `bson:"userId"`
	RequestID   string          `bson:"requestId"`
	Fingerprint string          `bson:"fingerprint"`
	Accepted    []syncAckModel  `bson:"accepted"`
	Conflicts   []syncRecordRef `bson:"conflictRefs,omitempty"`
	CreatedAt   time.Time       `bson:"createdAt"`
}

type syncRecordRef struct {
	EntityType string `bson:"entityType"`
	EntityID   string `bson:"entityId"`
}

type syncAckModel struct {
	EntityType     string `bson:"entityType"`
	EntityID       string `bson:"entityId"`
	Version        int    `bson:"version"`
	ServerRevision int64  `bson:"serverRevision"`
}
