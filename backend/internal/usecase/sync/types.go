package sync

import "time"

type SyncChange struct {
	EntityType           string
	EntityID             string
	Ciphertext           []byte
	Nonce                []byte
	Version              int
	IsDeleted            bool
	UpdatedAt            time.Time
	ServerRevision       uint64
	EncryptionKeyVersion int
	BaseRevision         *uint64
}

// SyncRejection is one change that was not processed; the rest of the request still is.
type SyncRejection struct {
	EntityType string
	EntityID   string
	Code       string
}

type SyncInput struct {
	ProtocolVersion int
	SchemaVersion   int
	RequestID       string
	DeviceID        string
	Cursor          uint64
	Changes         []SyncChange
}

type SyncAck struct {
	EntityType     string
	EntityID       string
	Version        int
	ServerRevision uint64
}

type SyncOutput struct {
	Rejected      []SyncRejection
	Accepted      []SyncAck
	ServerChanges []SyncChange
	Conflicts     []SyncChange
	NextCursor    uint64
	HasMore       bool
	Remaining     int64
	SyncedAt      time.Time
}
