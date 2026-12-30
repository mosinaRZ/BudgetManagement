package admin

import (
	"context"
	"time"

	"github.com/mosinaRZ/finance-sync-backend/internal/domain/apperror"
	"github.com/mosinaRZ/finance-sync-backend/internal/domain/entity"
	"github.com/mosinaRZ/finance-sync-backend/internal/domain/repository"
)

type RoleService interface {
	UpdateUserRole(context.Context, string, string, entity.Role) error
}

type adminCounter interface {
	CountActiveAdmins(context.Context) (int64, error)
}

type Service struct {
	users  repository.UserRepository
	audit  repository.AuditLogRepository
	admins adminCounter
}

// SetAdminCounter enables demoting an administrator; without it such a change is refused.
func (s *Service) SetAdminCounter(c adminCounter) { s.admins = c }

func NewRoleService(users repository.UserRepository, audit ...repository.AuditLogRepository) *Service {
	var a repository.AuditLogRepository
	if len(audit) > 0 {
		a = audit[0]
	}
	return &Service{users: users, audit: a}
}

func (s *Service) UpdateUserRole(ctx context.Context, actorUserID, userID string, role entity.Role) error {
	if s == nil || s.users == nil {
		return apperror.ErrInternal("role service is not configured")
	}
	if actorUserID == "" || userID == "" {
		return apperror.ErrValidation("user id is required")
	}
	if !role.Valid() {
		return apperror.ErrValidation("invalid user role")
	}

	if actorUserID == userID {
		return apperror.ErrForbidden("you cannot change your own role")
	}

	target, err := s.users.FindByID(ctx, userID)
	if err != nil {
		return err
	}
	if target.IsDeleted {
		return apperror.ErrConflict("a deleted account cannot be edited; restore it first")
	}
	if target.Role == entity.RoleAdmin && role != entity.RoleAdmin {
		if s.admins == nil {
			return apperror.ErrInternal("cannot verify the remaining administrators")
		}
		n, err := s.admins.CountActiveAdmins(ctx)
		if err != nil {
			return err
		}
		if n <= 1 {
			return apperror.ErrConflict("at least one active administrator must remain")
		}
	}
	oldRole := target.Role
	if err := s.users.UpdateRole(ctx, userID, role); err != nil {
		return err
	}
	if s.audit != nil {
		if err := s.audit.Create(ctx, &entity.AuditLog{
			ActorUserID: actorUserID, TargetUserID: userID, Action: "user_role_updated",
			OldValue: string(oldRole), NewValue: string(role), CreatedAt: time.Now().UTC(),
		}); err != nil {
			// Never silently report an administrative change as fully successful when
			// its audit trail could not be persisted. The caller can retry/reconcile.
			return apperror.ErrInternal("role changed but audit log could not be persisted", err)
		}
	}
	return nil
}
