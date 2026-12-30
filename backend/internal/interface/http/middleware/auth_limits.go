package middleware

import (
	"bytes"
	"crypto/sha256"
	"encoding/hex"
	"encoding/json"
	"io"
	"net/http"
	"strings"

	authusecase "github.com/mosinaRZ/finance-sync-backend/internal/usecase/auth"
)

// DeviceIDHeader is sent by newer apps with unauthenticated requests. It is chosen by the client,
// so it only ever adds a restriction on top of the IP and subject limits, never lifts one.
const DeviceIDHeader = "X-Device-ID"

// maxPeekBytes bounds the body read to find the subject; authentication requests are tiny.
const maxPeekBytes = 64 * 1024

// Subject extracts what a request is about (a phone number, a token) from its JSON body.
type Subject struct {
	Field string
	Phone bool
}

var (
	SubjectDestination  = Subject{Field: "destination", Phone: true}
	SubjectPhoneNumber  = Subject{Field: "phone_number", Phone: true}
	SubjectIdentifier   = Subject{Field: "identifier", Phone: true}
	SubjectRefreshToken = Subject{Field: "refresh_token"}
	SubjectRecovery     = Subject{Field: "recovery_session_token"}
	SubjectChallenge    = Subject{Field: "otp_challenge_id"}
)

// LimitByDevice limits per client-reported device id; requests without one are not affected.
func (rl *RateLimiter) LimitByDevice(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		device := strings.TrimSpace(r.Header.Get(DeviceIDHeader))
		if device == "" {
			next.ServeHTTP(w, r)
			return
		}
		rl.limit(next, w, r, "device", digest(device), "Too many requests from this device")
	})
}

// LimitBySubject limits per phone number or token, whatever address the requests come from: this
// is what stops guessing spread over many addresses. A body without the field is left to the
// handler, which rejects it.
func (rl *RateLimiter) LimitBySubject(subject Subject) func(http.Handler) http.Handler {
	return func(next http.Handler) http.Handler {
		return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
			value := peekField(r, subject.Field)
			if value == "" {
				next.ServeHTTP(w, r)
				return
			}
			if subject.Phone {
				if phone, err := authusecase.NormalizePhone(value); err == nil {
					value = phone
				}
			}
			rl.limit(next, w, r, "subject", digest(value), "Too many requests for this account")
		})
	}
}

// digest keeps phone numbers and tokens out of the limiter's memory and bounds the key length.
func digest(v string) string {
	sum := sha256.Sum256([]byte(v))
	return hex.EncodeToString(sum[:16])
}

// peekField reads one string field and puts the body back for the handler. Matching follows
// encoding/json (case-insensitive, last duplicate wins), exactly as the handler will decode it.
func peekField(r *http.Request, field string) string {
	if r.Body == nil {
		return ""
	}
	head, _ := io.ReadAll(io.LimitReader(r.Body, maxPeekBytes))
	r.Body = struct {
		io.Reader
		io.Closer
	}{io.MultiReader(bytes.NewReader(head), r.Body), r.Body}

	var body struct {
		Destination          string `json:"destination"`
		PhoneNumber          string `json:"phone_number"`
		Identifier           string `json:"identifier"`
		RefreshToken         string `json:"refresh_token"`
		RecoverySessionToken string `json:"recovery_session_token"`
		OTPChallengeID       string `json:"otp_challenge_id"`
	}
	if json.NewDecoder(bytes.NewReader(head)).Decode(&body) != nil {
		return ""
	}
	return strings.TrimSpace(map[string]string{
		"destination":            body.Destination,
		"phone_number":           body.PhoneNumber,
		"identifier":             body.Identifier,
		"refresh_token":          body.RefreshToken,
		"recovery_session_token": body.RecoverySessionToken,
		"otp_challenge_id":       body.OTPChallengeID,
	}[field])
}
