package repository

import (
	"context"
	"time"
)

// OTPSendLimits bounds how many SMS may be sent. Zero disables a limit.
type OTPSendLimits struct {
	PhoneHourly, PhoneDaily   int
	GlobalHourly, GlobalDaily int
}

// DefaultOTPSendLimits are generous for a person and bound the SMS bill of the whole service.
func DefaultOTPSendLimits() OTPSendLimits {
	return OTPSendLimits{PhoneHourly: 5, PhoneDaily: 10, GlobalHourly: 300, GlobalDaily: 2000}
}

// OTPQuotaResult tells whether one SMS may be sent now.
type OTPQuotaResult struct {
	Allowed bool
	// Global is true when the service-wide budget, not the phone number, refused.
	Global     bool
	RetryAfter time.Duration
}

// OTPQuotaRepository counts SMS sends durably. Reserve is atomic: concurrent requests can never
// send more than the limits. A reservation is kept even if delivery then fails, because the
// provider may have charged for it.
type OTPQuotaRepository interface {
	Reserve(ctx context.Context, destinationHash string, now time.Time, limits OTPSendLimits) (OTPQuotaResult, error)
}
