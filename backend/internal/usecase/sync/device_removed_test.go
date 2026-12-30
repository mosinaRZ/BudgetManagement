package sync_test

import (
	"context"
	"testing"

	"github.com/mosinaRZ/finance-sync-backend/internal/domain/apperror"
	"github.com/mosinaRZ/finance-sync-backend/internal/usecase/mocks"
	syncUsecase "github.com/mosinaRZ/finance-sync-backend/internal/usecase/sync"
	"github.com/stretchr/testify/assert"
)

// M-04: a removed device gets a specific code, not the generic FORBIDDEN.
func TestSyncFromRemovedDeviceSaysSo(t *testing.T) {
	devices := &mocks.MockDeviceRepository{ExistsFunc: func(context.Context, string, string) (bool, error) { return false, nil }}
	u := syncUsecase.NewSyncUsecase(&mocks.MockSyncRepository{}, devices)
	_, err := u.Execute(context.Background(), "u", syncUsecase.SyncInput{RequestID: "r", DeviceID: "d"})
	code, _ := apperror.CodeOf(err)
	assert.Equal(t, apperror.CodeDeviceRemoved, code)
}
