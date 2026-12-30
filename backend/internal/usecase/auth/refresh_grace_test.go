package auth

import (
	"context"
	"testing"
	"time"

	"github.com/mosinaRZ/finance-sync-backend/internal/domain/apperror"
	"github.com/mosinaRZ/finance-sync-backend/internal/domain/entity"
	infraauth "github.com/mosinaRZ/finance-sync-backend/internal/infrastructure/auth"
	"github.com/mosinaRZ/finance-sync-backend/internal/usecase/mocks"
)

// tokenStore behaves like the Mongo repository, in memory.
type tokenStore struct {
	tokens map[string]*entity.RefreshToken
}

func (s *tokenStore) Create(_ context.Context, t *entity.RefreshToken) error {
	c := *t
	s.tokens[t.TokenHash] = &c
	return nil
}
func (s *tokenStore) FindByHash(_ context.Context, h string) (*entity.RefreshToken, error) {
	t, ok := s.tokens[h]
	if !ok {
		return nil, apperror.ErrNotFound("refresh token not found")
	}
	c := *t
	return &c, nil
}
func (s *tokenStore) Revoke(_ context.Context, h string) error {
	if s.tokens[h].RevokedAt != nil {
		return apperror.ErrConflict("refresh token already revoked")
	}
	now := time.Now()
	s.tokens[h].RevokedAt = &now
	return nil
}
func (s *tokenStore) RevokeAllForUser(ctx context.Context, _ string) error {
	for h, t := range s.tokens {
		if t.RevokedAt == nil {
			_ = s.Revoke(ctx, h)
		}
	}
	return nil
}
func (s *tokenStore) RevokeByUserAndDevice(ctx context.Context, u, _ string) error {
	return s.RevokeAllForUser(ctx, u)
}
func (s *tokenStore) LinkSuccessor(_ context.Context, old, next string) error {
	s.tokens[old].ReplacedByHash = next
	return nil
}
func (s *tokenStore) TakeGrace(ctx context.Context, old, next string) (bool, error) {
	if s.tokens[old].GraceUsedAt != nil {
		return false, nil
	}
	now := time.Now()
	s.tokens[old].GraceUsedAt = &now
	return s.Revoke(ctx, next) == nil, nil
}
func (s *tokenStore) live() (n int) {
	for _, t := range s.tokens {
		if t.RevokedAt == nil {
			n++
		}
	}
	return n
}

const stolen = "first-refresh-token"

func graceFixture() (*ServiceImpl, *tokenStore) {
	hash := infraauth.HashRefreshToken(stolen)
	store := &tokenStore{tokens: map[string]*entity.RefreshToken{
		hash: {TokenHash: hash, UserID: "u1", DeviceID: "d1", ExpiresAt: time.Now().Add(time.Hour)},
	}}
	user := &entity.User{ID: "u1", Role: entity.RoleUser}
	users := &mocks.MockUserRepository{FindByIDFunc: func(context.Context, string) (*entity.User, error) { return user, nil }}
	return NewService(users, store, testKeys, time.Minute, time.Hour), store
}

func refresh(s *ServiceImpl, token, device string) (RefreshOutput, error) {
	return s.Refresh(context.Background(), RefreshInput{RefreshToken: token, DeviceID: device})
}

func TestLostRefreshResponseCanBeRetriedOnce(t *testing.T) {
	s, store := graceFixture()
	if _, err := refresh(s, stolen, "d1"); err != nil { // response "lost"
		t.Fatal(err)
	}
	if _, err := refresh(s, stolen, "d1"); err != nil {
		t.Fatalf("retry from the same device: %v", err)
	}
	if store.live() != 1 {
		t.Fatalf("exactly one token must stay valid, got %d", store.live())
	}
	_, err := refresh(s, stolen, "d1")
	requireCode(t, err, apperror.CodeUnauthorized)
	if store.live() != 0 {
		t.Fatal("a second replay must revoke everything")
	}
}

func TestReplayFromAnotherDeviceOrWithoutOneIsTheft(t *testing.T) {
	for _, device := range []string{"attacker", ""} {
		s, store := graceFixture()
		if _, err := refresh(s, stolen, "d1"); err != nil {
			t.Fatal(err)
		}
		_, err := refresh(s, stolen, device)
		requireCode(t, err, apperror.CodeUnauthorized)
		if store.live() != 0 {
			t.Fatalf("device %q: sessions survived a replay", device)
		}
	}
}

func TestReplayAfterTheSuccessorWasUsedIsTheft(t *testing.T) {
	s, store := graceFixture()
	first, _ := refresh(s, stolen, "d1")
	if _, err := refresh(s, first.RefreshToken, "d1"); err != nil {
		t.Fatal(err)
	}
	_, err := refresh(s, stolen, "d1")
	requireCode(t, err, apperror.CodeUnauthorized)
	if store.live() != 0 {
		t.Fatal("sessions survived")
	}
}

// A thief who knows the device id and wins the race is exposed by the owner's next refresh.
func TestGraceUsedByAThiefIsDetectedWhenTheOwnerContinues(t *testing.T) {
	s, store := graceFixture()
	owner, _ := refresh(s, stolen, "d1")
	if _, err := refresh(s, stolen, "d1"); err != nil {
		t.Fatal(err)
	}
	_, err := refresh(s, owner.RefreshToken, "d1")
	requireCode(t, err, apperror.CodeUnauthorized)
	if store.live() != 0 {
		t.Fatal("the thief's token must die too")
	}
}

func TestReplayAfterTheWindowIsTheft(t *testing.T) {
	s, store := graceFixture()
	_, _ = refresh(s, stolen, "d1")
	past := time.Now().Add(-DefaultRefreshGrace - time.Second)
	store.tokens[infraauth.HashRefreshToken(stolen)].RevokedAt = &past
	_, err := refresh(s, stolen, "d1")
	requireCode(t, err, apperror.CodeUnauthorized)
}
