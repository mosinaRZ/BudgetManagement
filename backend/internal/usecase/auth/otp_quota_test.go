package auth

import (
	"context"
	"testing"
	"time"

	"github.com/mosinaRZ/finance-sync-backend/internal/domain/apperror"
	"github.com/mosinaRZ/finance-sync-backend/internal/domain/entity"
	"github.com/mosinaRZ/finance-sync-backend/internal/domain/repository"
	"github.com/stretchr/testify/assert"
	"github.com/stretchr/testify/require"
)

type quotaMock struct{ result repository.OTPQuotaResult }

func (q quotaMock) Reserve(context.Context, string, time.Time, repository.OTPSendLimits) (repository.OTPQuotaResult, error) {
	return q.result, nil
}

func TestOTPOverQuotaSendsNothing(t *testing.T) {
	repo, delivery := &otpRepoMock{}, &deliveryMock{}
	s := NewOTPService(repo, delivery, testKeys, time.Minute)
	s.SetSendQuota(quotaMock{repository.OTPQuotaResult{RetryAfter: time.Hour}}, repository.DefaultOTPSendLimits())

	_, err := s.Request(context.Background(), RequestOTPInput{Destination: "+989121234567", Channel: "sms", Purpose: entity.OTPPurposeRegister})

	var appErr *apperror.AppError
	require.ErrorAs(t, err, &appErr)
	assert.Equal(t, apperror.CodeRateLimited, appErr.Code)
	assert.Equal(t, time.Hour, appErr.RetryAfter)
	assert.Empty(t, delivery.code)
	assert.Nil(t, repo.c)
}
