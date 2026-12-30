package middleware

import (
	"context"
	"net"
	"net/http"
	"strings"
	"sync"
	"time"

	"github.com/mosinaRZ/finance-sync-backend/internal/domain/apperror"
	"github.com/mosinaRZ/finance-sync-backend/internal/interface/http/contextkeys"
	"github.com/mosinaRZ/finance-sync-backend/internal/pkg/response"
	"golang.org/x/time/rate"
)

type RateLimitStore interface {
	// Allow takes one token. When refused it also reports when the next token is available.
	Allow(ctx context.Context, key string, limit rate.Limit, burst int) (bool, time.Duration, error)
}

const (
	// limiterIdleTTL is how long an idle key is kept before it becomes eligible for eviction.
	limiterIdleTTL = 3 * time.Minute
	// limiterSweepInterval bounds how often the map is scanned for idle keys, so the
	// per-request cost stays O(1) instead of O(number of tracked clients).
	limiterSweepInterval = time.Minute
)

// memoryRateLimitStore is an in-process token-bucket store. It is correct for a
// single API instance (the supported deployment topology): state is lost on
// restart and is not shared between processes.
type memoryRateLimitStore struct {
	mu        sync.Mutex
	clients   map[string]*clientLimiter
	lastSweep time.Time
	now       func() time.Time
}
type clientLimiter struct {
	limiter  *rate.Limiter
	lastSeen time.Time
	// ttl is at least the time a drained bucket needs to refill, so that eviction can never
	// hand a client a fresh burst early.
	ttl time.Duration
}

func NewMemoryRateLimitStore() RateLimitStore {
	return NewMemoryRateLimitStoreWithClock(time.Now)
}

// NewMemoryRateLimitStoreWithClock is NewMemoryRateLimitStore with an injectable clock.
func NewMemoryRateLimitStoreWithClock(now func() time.Time) RateLimitStore {
	return &memoryRateLimitStore{clients: make(map[string]*clientLimiter), lastSweep: now(), now: now}
}
func (s *memoryRateLimitStore) Allow(_ context.Context, key string, r rate.Limit, burst int) (bool, time.Duration, error) {
	s.mu.Lock()
	defer s.mu.Unlock()
	now := s.now()
	if now.Sub(s.lastSweep) >= limiterSweepInterval {
		for k, c := range s.clients {
			if now.Sub(c.lastSeen) > c.ttl {
				delete(s.clients, k)
			}
		}
		s.lastSweep = now
	}
	c := s.clients[key]
	if c == nil {
		ttl := limiterIdleTTL
		if r > 0 {
			if refill := time.Duration(float64(burst) / float64(r) * float64(time.Second)); refill > ttl {
				ttl = refill
			}
		}
		c = &clientLimiter{limiter: rate.NewLimiter(r, burst), ttl: ttl}
		s.clients[key] = c
	}
	c.lastSeen = now
	reservation := c.limiter.ReserveN(now, 1)
	if !reservation.OK() {
		return false, time.Minute, nil
	}
	if delay := reservation.DelayFrom(now); delay > 0 {
		// A refused request must not consume the token it would have had to wait for.
		reservation.CancelAt(now)
		return false, delay, nil
	}
	return true, 0, nil
}

// RateLimiter applies a token-bucket limit per client (IP or user).
//
// Several limiters usually share one RateLimitStore. The store creates a bucket the first time a
// key is seen and keeps the rate/burst of that first call for the key's lifetime, so two limiters
// that map the same client to the same key silently share one bucket (and the parameters of
// whichever ran first). To rule that out, every limiter has a mandatory scope that is part of the
// key: limiters with different scopes can never collide, whatever the store.
type RateLimiter struct {
	scope          string
	store          RateLimitStore
	r              rate.Limit
	burst          int
	trustedProxies []*net.IPNet
}

// normalizeScope returns the scope as it is used in keys. An empty scope is a programming error:
// it would put the limiter back in the shared, collision-prone key space.
func normalizeScope(scope string) string {
	scope = strings.TrimSpace(scope)
	if scope == "" {
		panic("middleware: rate limiter scope must not be empty")
	}
	if strings.Contains(scope, ":") {
		panic("middleware: rate limiter scope must not contain ':'")
	}
	return scope
}

func NewRateLimiter(scope string, r rate.Limit, burst int) *RateLimiter {
	return &RateLimiter{scope: normalizeScope(scope), store: NewMemoryRateLimitStore(), r: r, burst: burst}
}
func NewRateLimiterWithStore(scope string, store RateLimitStore, r rate.Limit, burst int) *RateLimiter {
	if store == nil {
		store = NewMemoryRateLimitStore()
	}
	return &RateLimiter{scope: normalizeScope(scope), store: store, r: r, burst: burst}
}
func NewRateLimiterWithStoreAndProxies(scope string, store RateLimitStore, r rate.Limit, burst int, trusted []*net.IPNet) *RateLimiter {
	if store == nil {
		store = NewMemoryRateLimitStore()
	}
	return &RateLimiter{scope: normalizeScope(scope), store: store, r: r, burst: burst, trustedProxies: trusted}
}

// key builds the store key "<scope>:<kind>:<subject>", e.g. "otp:ip:203.0.113.7".
func (rl *RateLimiter) key(kind, subject string) string {
	return rl.scope + ":" + kind + ":" + subject
}

// limit admits the request if the bucket of (kind, subject) still has a token.
func (rl *RateLimiter) limit(next http.Handler, w http.ResponseWriter, r *http.Request, kind, subject, message string) {
	allowed, wait, err := rl.store.Allow(r.Context(), rl.key(kind, subject), rl.r, rl.burst)
	if err != nil {
		response.Error(w, apperror.ErrInternal("rate limiter unavailable"))
		return
	}
	if !allowed {
		response.Error(w, apperror.ErrRateLimitedAfter(message, wait))
		return
	}
	next.ServeHTTP(w, r)
}

func (rl *RateLimiter) LimitByIP(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		rl.limit(next, w, r, "ip", ClientIP(r, rl.trustedProxies), "Too many requests from this IP")
	})
}

func (rl *RateLimiter) LimitByUser(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		userID, ok := contextkeys.UserID(r.Context())
		if !ok || userID == "" {
			response.Error(w, apperror.ErrUnauthorized("User context not found for rate limiting"))
			return
		}
		rl.limit(next, w, r, "user", userID, "Too many requests")
	})
}

// LimitByUserDevice gives every device of an account its own bucket, so one device restoring its
// data does not starve the others. Tokens without a device id share the account's bucket.
func (rl *RateLimiter) LimitByUserDevice(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		userID, ok := contextkeys.UserID(r.Context())
		if !ok || userID == "" {
			response.Error(w, apperror.ErrUnauthorized("User context not found for rate limiting"))
			return
		}
		deviceID, _ := contextkeys.DeviceID(r.Context())
		rl.limit(next, w, r, "device", userID+"|"+deviceID, "Too many sync requests")
	})
}

// ClientIP trusts forwarding headers only when the immediate peer is in the configured proxy CIDRs.
func ClientIP(r *http.Request, trusted []*net.IPNet) string {
	remote := r.RemoteAddr
	host, _, err := net.SplitHostPort(remote)
	if err != nil {
		host = remote
	}
	peer := net.ParseIP(strings.TrimSpace(host))
	trustedPeer := false
	if peer != nil {
		for _, n := range trusted {
			if n.Contains(peer) {
				trustedPeer = true
				break
			}
		}
	}
	if trustedPeer {
		// Proxies append to the list, so only its right end is trustworthy: take the last
		// address that is not one of our own proxies. Anything further left is client input.
		if xff := strings.Join(r.Header.Values("X-Forwarded-For"), ","); xff != "" {
			hops := strings.Split(xff, ",")
			for i := len(hops) - 1; i >= 0; i-- {
				hop := net.ParseIP(strings.TrimSpace(hops[i]))
				if hop == nil {
					break
				}
				if !containsIP(trusted, hop) {
					return hop.String()
				}
			}
		}
		if real := strings.TrimSpace(r.Header.Get("X-Real-IP")); net.ParseIP(real) != nil {
			return real
		}
	}
	if peer != nil {
		return peer.String()
	}
	return host
}

func containsIP(networks []*net.IPNet, ip net.IP) bool {
	for _, n := range networks {
		if n.Contains(ip) {
			return true
		}
	}
	return false
}
