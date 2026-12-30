package auth

import (
	"context"
	"testing"
	"time"

	"github.com/mosinaRZ/finance-sync-backend/internal/domain/entity"
	"github.com/mosinaRZ/finance-sync-backend/internal/usecase/mocks"
	"github.com/stretchr/testify/assert"
	"github.com/stretchr/testify/require"
)

type oneTokenRepo struct {
	mocks.MockRefreshTokenRepository
	token *entity.RefreshToken
}

func (r *oneTokenRepo) FindByHash(context.Context, string) (*entity.RefreshToken, error) {
	return r.token, nil
}
func (r *oneTokenRepo) Revoke(context.Context, string) error                        { return nil }
func (r *oneTokenRepo) RevokeByUserAndDevice(context.Context, string, string) error { return nil }

type removedDevices struct {
	mocks.MockDeviceRepository
	removed []string
}

func (d *removedDevices) Revoke(_ context.Context, _, id string) error {
	d.removed = append(d.removed, id)
	return nil
}

// M-07: signing out ends one device's session, not every access token of the account.
func TestLogoutKeepsOtherDevicesSessions(t *testing.T) {
	bumped := false
	users := &mocks.MockUserRepository{IncrementSessionVersionFunc: func(context.Context, string) (uint64, error) { bumped = true; return 2, nil }}
	refresh := &oneTokenRepo{token: &entity.RefreshToken{UserID: "u", DeviceID: "phone"}}
	devices := &removedDevices{}
	s := NewService(users, refresh, testKeys, time.Minute, time.Hour, nil)
	s.SetDeviceRepository(devices)

	require.NoError(t, s.Logout(context.Background(), "raw"))

	assert.False(t, bumped, "session version is shared by all devices")
	assert.Equal(t, []string{"phone"}, devices.removed)

	// A token that is not bound to a device cannot be singled out.
	refresh.token = &entity.RefreshToken{UserID: "u"}
	require.NoError(t, s.Logout(context.Background(), "raw"))
	assert.True(t, bumped)
}
