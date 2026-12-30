package http

import (
	"net"
	"net/http"
	"time"

	"github.com/mosinaRZ/finance-sync-backend/internal/interface/http/middleware"
	"golang.org/x/time/rate"
)

// budget is a token bucket: `burst` requests at once, then one every `every`.
type budget struct {
	every time.Duration
	burst int
}

// authPolicy limits one group of unauthenticated routes on three independent dimensions.
//
// Iranian mobile operators put very many subscribers behind one address (CGNAT), so the address
// budget is generous and only bounds floods; the tight budgets are per phone number or token and
// per device. A zero budget switches a dimension off.
type authPolicy struct{ ip, device, subject budget }

var (
	// SMS costs money: the per-number hourly/daily caps and the global cap live in the OTP service.
	otpPolicy = authPolicy{ip: budget{20 * time.Second, 30}, device: budget{time.Minute, 5}, subject: budget{time.Minute, 3}}
	// Password, registration and recovery attempts (the account lockout applies on top).
	attemptPolicy = authPolicy{ip: budget{2 * time.Second, 40}, device: budget{10 * time.Second, 15}, subject: budget{30 * time.Second, 10}}
	// Public KDF parameters, requested before every sign-in.
	paramsPolicy = authPolicy{ip: budget{time.Second, 60}, device: budget{5 * time.Second, 20}, subject: budget{10 * time.Second, 20}}
	// Refresh and sign-out carry a 256-bit token nobody can guess: never let neighbours on the
	// same address sign each other out.
	sessionPolicy = authPolicy{ip: budget{100 * time.Millisecond, 600}, device: budget{5 * time.Second, 30}, subject: budget{10 * time.Second, 6}}
)

type limiterFactory struct {
	store   middleware.RateLimitStore
	proxies []*net.IPNet
}

func (f limiterFactory) limiter(scope string, b budget) *middleware.RateLimiter {
	return middleware.NewRateLimiterWithStoreAndProxies(scope, f.store, rate.Every(b.every), b.burst, f.proxies)
}

// auth builds the middleware chain of a policy: address first, so that a flood from one address
// cannot use up the budget of somebody else's phone number.
func (f limiterFactory) auth(scope string, p authPolicy, subject middleware.Subject) []func(http.Handler) http.Handler {
	return []func(http.Handler) http.Handler{
		f.limiter(scope+"-ip", p.ip).LimitByIP,
		f.limiter(scope+"-device", p.device).LimitByDevice,
		f.limiter(scope+"-subject", p.subject).LimitBySubject(subject),
	}
}
