package admin

import (
	"context"
	"testing"

	"github.com/mosinaRZ/finance-sync-backend/internal/domain/entity"
	"github.com/mosinaRZ/finance-sync-backend/internal/usecase/mocks"
	"github.com/stretchr/testify/assert"
)

// P-06: the older role route must not bypass the console's guards.
func TestRoleRouteKeepsAnAdministrator(t *testing.T) {
	changed := false
	users := &mocks.MockUserRepository{
		FindByIDFunc: func(_ context.Context, id string) (*entity.User, error) {
			return &entity.User{ID: id, Role: entity.RoleAdmin}, nil
		},
		UpdateRoleFunc: func(context.Context, string, entity.Role) error { changed = true; return nil },
	}
	s := NewRoleService(users)
	assert.Error(t, s.UpdateUserRole(context.Background(), "a1", "a1", entity.RoleUser), "own role")
	s.SetAdminCounter(&fakeQuery{admins: 1})
	assert.Error(t, s.UpdateUserRole(context.Background(), "a1", "a2", entity.RoleUser), "last administrator")
	assert.False(t, changed)
	s.SetAdminCounter(&fakeQuery{admins: 2})
	assert.NoError(t, s.UpdateUserRole(context.Background(), "a1", "a2", entity.RoleUser))
}
