package dto

import "time"

type SyncChangeDTO struct {
	EntityType           string    `json:"entityType" validate:"required,oneof=TRANSACTION CATEGORY BUDGET_LIMIT DEBT_CREDIT SAVING_GOAL SAVING_GOAL_OPERATION DEBT_PAYMENT"`
	EntityID             string    `json:"entityId" validate:"required,uuid,max=128"`
	Ciphertext           string    `json:"ciphertext"`
	Nonce                string    `json:"nonce"`
	Version              int       `json:"version" validate:"required,min=1"`
	IsDeleted            bool      `json:"isDeleted"`
	UpdatedAt            time.Time `json:"updatedAt" validate:"required"`
	ServerRevision       uint64    `json:"serverRevision"`
	EncryptionKeyVersion int       `json:"encryptionKeyVersion" validate:"required,min=1,max=255"`
	BaseRevision         *uint64   `json:"baseRevision,omitempty"`
}

type SyncRequest struct {
	ProtocolVersion int             `json:"protocolVersion" validate:"required,eq=1"`
	SchemaVersion   int             `json:"schemaVersion" validate:"required,eq=1"`
	RequestID       string          `json:"requestId" validate:"required,max=128"`
	DeviceID        string          `json:"deviceId" validate:"required,max=128"`
	Cursor          string          `json:"cursor" validate:"max=32"`
	Changes         []SyncChangeDTO `json:"changes" validate:"max=100"` // each change is validated on its own
}

// SyncAckDTO acknowledges one submitted change. Added after protocol version 1 shipped: older
// apps ignore the field, and newer apps fall back to the pulled changes when it is absent.
type SyncAckDTO struct {
	EntityType     string `json:"entityType"`
	EntityID       string `json:"entityId"`
	Version        int    `json:"version"`
	ServerRevision uint64 `json:"serverRevision"`
}

type SyncRejectionDTO struct {
	EntityType string `json:"entityType"`
	EntityID   string `json:"entityId"`
	Code       string `json:"code"`
}

type SyncResponse struct {
	Rejected      []SyncRejectionDTO `json:"rejected"`
	Accepted      []SyncAckDTO       `json:"accepted"`
	ServerChanges []SyncChangeDTO    `json:"changes"`
	Conflicts     []SyncChangeDTO    `json:"conflicts"`
	NextCursor    string             `json:"nextCursor"`
	HasMore       bool               `json:"hasMore"`
	// Remaining is how many records follow nextCursor; added for restore progress.
	Remaining int64     `json:"remaining,omitempty"`
	SyncedAt  time.Time `json:"syncedAt"`
}
