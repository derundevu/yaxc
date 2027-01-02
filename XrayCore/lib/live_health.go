package lib

import (
	"bytes"
	"context"
	"encoding/hex"
	"encoding/json"
	"errors"
	"io"
	"net/url"
	"strconv"
	"strings"
	"sync"
	"sync/atomic"
	"time"

	"github.com/xtls/xray-core/app/observatory"
	"github.com/xtls/xray-core/app/router"
	"github.com/xtls/xray-core/app/routing"
	"github.com/xtls/xray-core/common/buf"
	v2net "github.com/xtls/xray-core/common/net"
	"github.com/xtls/xray-core/common/serial"
	"github.com/xtls/xray-core/common/session"
	"github.com/xtls/xray-core/core"
)

const liveHealthMetadata = "_yaxcLiveHealth"
const liveHealthBackgroundInterval = 120 * time.Second

// Changes are serialized by lifecycleMu; false defaults interactive probing on.
var liveHealthBackground atomic.Bool

type liveHealthOptions struct {
	interval          time.Duration
	timeout           time.Duration
	concurrency       int
	failureThreshold  int
	recoveryThreshold int
	staleAfter        time.Duration
}

var liveHealthDefaults = liveHealthOptions{
	interval: 10 * time.Second, timeout: 5 * time.Second, concurrency: 4,
	failureThreshold: 2, recoveryThreshold: 3, staleAfter: 35 * time.Second,
}

type healthMemberConfig struct {
	ProfileID   int64  `json:"profileId"`
	Tag         string `json:"tag"`
	Fingerprint string `json:"fingerprint"`
}

type healthGroupConfig struct {
	ID                string               `json:"id"`
	Strategy          string               `json:"strategy"`
	BalancerTag       string               `json:"balancerTag"`
	BlockTag          string               `json:"blockTag"`
	SelectedProfileID *int64               `json:"selectedProfileId"`
	Members           []healthMemberConfig `json:"members"`
}

type healthConfig struct {
	URL             string              `json:"url"`
	FallbackURL     string              `json:"fallbackUrl"`
	IntervalSeconds *int                `json:"intervalSeconds"`
	Groups          []healthGroupConfig `json:"groups"`
}

type healthProbeFailure struct {
	Kind       string `json:"kind"`
	HTTPStatus int    `json:"httpStatus,omitempty"`
}

type healthRoundResult struct {
	alive             bool
	delay             int64
	primary, fallback healthProbeFailure
}

type healthRecord struct {
	key, tag            string
	state               string
	failures, successes int
	recovering          bool
	checkedAt           time.Time
	delayMs             int64
	primaryFailure      healthProbeFailure
	fallbackFailure     healthProbeFailure
	next                time.Time
	lastStarted         time.Time
	wakeGraceUntil      time.Time
	inFlight            bool
	cancel              context.CancelFunc
}

type healthCandidateSnapshot struct {
	tags       []string
	validUntil time.Time
}

type healthCandidates struct {
	snapshot atomic.Pointer[healthCandidateSnapshot]
}

func (c *healthCandidates) Candidates() []string {
	snapshot := c.snapshot.Load()
	if snapshot == nil || !time.Now().Before(snapshot.validUntil) {
		return nil
	}
	return snapshot.tags
}

type healthGroup struct {
	config     healthGroupConfig
	records    []*healthRecord
	tags       []string
	rejectTag  string
	candidates *healthCandidates
}

type healthPlan struct {
	url, fallbackURL string
	options          liveHealthOptions
	groups           []*healthGroup
	records          map[string]*healthRecord
}

// The stock observers have immutable prefix selectors and legacy unknown/error
// fallback semantics. This managed lifetime reuses Observatory.Probe, but binds
// observations to immutable graph versions and publishes fail-closed candidates.
// It never obtains lifecycleMu, so Stop can cancel and join every worker before
// closing the core while retaining that lock.
type liveHealth struct {
	mu         sync.Mutex
	ctx        context.Context
	cancel     context.CancelFunc
	dispatcher routing.Dispatcher
	options    liveHealthOptions
	plan       *healthPlan
	changed    chan struct{}
	workers    sync.WaitGroup
	failed     bool
	started    bool
	background bool
}

type healthProbeDispatcher struct{ routing.Dispatcher }

func (d healthProbeDispatcher) Dispatch(ctx context.Context, dest v2net.Destination) (*buf.Link, error) {
	// Tagged dialing creates a fresh session and suppresses DNS for its
	// bootstrap callers. A health GET is application traffic: keep its forced
	// outbound tag, but let that outbound apply its configured targetStrategy.
	if content := session.ContentFromContext(ctx); content != nil {
		content.SkipDNSResolve = false
	}
	return d.Dispatcher.Dispatch(ctx, dest)
}

func parseHealthProbeURL(raw string) *url.URL {
	parsed, err := url.Parse(raw)
	if err != nil || (parsed.Scheme != "http" && parsed.Scheme != "https") || parsed.Hostname() == "" || parsed.User != nil || strings.Contains(raw, "#") {
		return nil
	}
	return parsed
}

func parseHealthConfig(document map[string]any, entries map[string]*liveOutbound) (*healthConfig, error) {
	value, exists := document[liveHealthMetadata]
	if !exists {
		return nil, nil
	}
	metadata := object(value)
	if interval, exists := metadata["intervalSeconds"]; exists && interval == nil {
		return nil, errors.New("managed availability intervalSeconds must be an integer from 5 to 3600")
	}
	encoded, err := json.Marshal(value)
	if err != nil {
		return nil, err
	}
	decoder := json.NewDecoder(bytes.NewReader(encoded))
	decoder.DisallowUnknownFields()
	var config healthConfig
	if err := decoder.Decode(&config); err != nil {
		return nil, errors.New("invalid managed availability metadata")
	}
	if err := decoder.Decode(new(any)); err != io.EOF {
		return nil, errors.New("invalid managed availability metadata")
	}
	if config.IntervalSeconds != nil && (*config.IntervalSeconds < 5 || *config.IntervalSeconds > 3600) {
		return nil, errors.New("managed availability intervalSeconds must be an integer from 5 to 3600")
	}
	primary := parseHealthProbeURL(config.URL)
	if primary == nil || len(config.Groups) == 0 {
		return nil, errors.New("managed availability requires an absolute HTTP(S) probe URL and groups")
	}
	if _, exists := metadata["fallbackUrl"]; exists || config.FallbackURL != "" {
		fallback := parseHealthProbeURL(config.FallbackURL)
		if fallback == nil || fallback.String() == primary.String() {
			return nil, errors.New("managed availability requires a distinct absolute HTTP(S) fallback probe URL")
		}
	}
	balancers := make(map[string]map[string]any)
	values, _ := object(document["routing"])["balancers"].([]any)
	for _, value := range values {
		balancer := object(value)
		tag := stringValue(balancer["tag"])
		if _, exists := balancers[tag]; exists {
			return nil, errors.New("duplicate routing balancer")
		}
		balancers[tag] = balancer
	}
	groupIDs, balancerIDs := make(map[string]bool), make(map[string]bool)
	for _, group := range config.Groups {
		if group.ID == "" || groupIDs[group.ID] || group.BalancerTag == "" || balancerIDs[group.BalancerTag] || len(group.Members) == 0 {
			return nil, errors.New("invalid or duplicate managed availability group")
		}
		groupIDs[group.ID], balancerIDs[group.BalancerTag] = true, true
		if group.Strategy != "Select" && group.Strategy != "Random" && group.Strategy != "RoundRobin" && group.Strategy != "LeastPing" {
			return nil, errors.New("unknown managed availability strategy")
		}
		block := entries[group.BlockTag]
		if block == nil || (stringValue(block.config["protocol"]) != "blackhole" && stringValue(block.config["protocol"]) != "block") {
			return nil, errors.New("managed availability requires an explicit blackhole outbound")
		}
		balancer := balancers[group.BalancerTag]
		selectors, ok := balancer["selector"].([]any)
		strategy := stringValue(object(balancer["strategy"])["type"])
		wanted := "random"
		if group.Strategy == "RoundRobin" {
			wanted = "roundrobin"
		}
		if balancer == nil || !ok || len(selectors) != 1 || stringValue(selectors[0]) != group.BlockTag || !strings.EqualFold(strategy, wanted) || stringValue(balancer["fallbackTag"]) != "" {
			return nil, errors.New("managed availability balancer must start blocked without an observer fallback")
		}
		ids, tags := make(map[int64]bool), make(map[string]bool)
		for _, member := range group.Members {
			fingerprint, hashErr := hex.DecodeString(member.Fingerprint)
			if member.ProfileID <= 0 || ids[member.ProfileID] || member.Tag == "" || member.Tag == group.BlockTag || tags[member.Tag] || entries[member.Tag] == nil || hashErr != nil || len(fingerprint) != 32 {
				return nil, errors.New("invalid or missing managed availability member")
			}
			ids[member.ProfileID], tags[member.Tag] = true, true
		}
		if group.SelectedProfileID != nil && (!ids[*group.SelectedProfileID] || (group.Strategy == "Select" && group.Members[0].ProfileID != *group.SelectedProfileID)) {
			return nil, errors.New("managed availability preferred member is missing or out of order")
		}
	}
	return &config, nil
}

func validateHealthDocument(document map[string]any) error {
	if _, exists := document[liveHealthMetadata]; !exists {
		return nil
	}
	ordered, err := outboundDocuments(document)
	if err != nil {
		return err
	}
	entries := make(map[string]*liveOutbound, len(ordered))
	for _, entry := range ordered {
		entries[entry.key] = entry
	}
	_, err = parseHealthConfig(document, entries)
	return err
}

func outboundRuntimeTag(entry *liveOutbound) string {
	if entry.physical != "" {
		return entry.physical
	}
	return entry.key
}

func prepareLiveHealth(server *core.Instance, document map[string]any, entries map[string]*liveOutbound, previous *liveHealth) (*liveHealth, *healthPlan, error) {
	config, err := parseHealthConfig(document, entries)
	if err != nil || config == nil {
		return nil, nil, err
	}
	monitor := previous
	if monitor == nil {
		dispatcher := server.Dispatcher
		if dispatcher == nil {
			return nil, nil, errors.New("managed availability requires the core dispatcher")
		}
		ctx, cancel := context.WithCancel(server.Context())
		monitor = &liveHealth{ctx: ctx, cancel: cancel, dispatcher: healthProbeDispatcher{dispatcher}, options: liveHealthDefaults, changed: make(chan struct{}), background: liveHealthBackground.Load()}
	}
	monitor.mu.Lock()
	defer monitor.mu.Unlock()
	options := monitor.options
	if config.IntervalSeconds != nil {
		options.interval = time.Duration(*config.IntervalSeconds) * time.Second
		options.staleAfter = 3*options.interval + options.timeout
	}
	plan := &healthPlan{url: config.URL, fallbackURL: config.FallbackURL, options: options, records: make(map[string]*healthRecord)}
	endpoints := plan.url + "\x00" + plan.fallbackURL + "\x00"
	for _, config := range config.Groups {
		group := &healthGroup{config: config, rejectTag: outboundRuntimeTag(entries[config.BlockTag]), candidates: &healthCandidates{}}
		for _, member := range config.Members {
			entry := entries[member.Tag]
			version := entry.version
			if version == "" {
				version = outboundRuntimeTag(entry)
			}
			key := endpoints + version
			record := plan.records[key]
			if record == nil && monitor.plan != nil && !monitor.failed {
				record = monitor.plan.records[key]
			}
			if record == nil {
				record = &healthRecord{key: key, tag: version, state: "checking", delayMs: -1}
			}
			plan.records[key] = record
			group.records = append(group.records, record)
			group.tags = append(group.tags, outboundRuntimeTag(entry))
		}
		plan.groups = append(plan.groups, group)
	}
	return monitor, plan, nil
}

func (p *healthPlan) managedCandidates() map[string]router.ManagedBalancerCandidates {
	if p == nil {
		return nil
	}
	result := make(map[string]router.ManagedBalancerCandidates, len(p.groups))
	for _, group := range p.groups {
		result[group.config.BalancerTag] = router.ManagedBalancerCandidates{Source: group.candidates, RejectTag: group.rejectTag}
	}
	return result
}

func bindInitialHealth(server *core.Instance, config *core.Config, plan *healthPlan) error {
	runtimeRouter := server.Router
	if runtimeRouter == nil {
		return errors.New("managed availability requires the mutable router")
	}
	for _, app := range config.App {
		if app.Type != serial.GetMessageType(&router.Config{}) {
			continue
		}
		value, err := app.GetInstance()
		if err != nil {
			return err
		}
		return runtimeRouter.ReloadRulesWithCandidates(value.(*router.Config), "", plan.managedCandidates(), nil)
	}
	return errors.New("managed availability requires routing configuration")
}

func (h *liveHealth) signalLocked() {
	close(h.changed)
	h.changed = make(chan struct{})
}

func (h *liveHealth) effectiveIntervalLocked(options liveHealthOptions) time.Duration {
	if h.background && options.interval < liveHealthBackgroundInterval {
		return liveHealthBackgroundInterval
	}
	return options.interval
}

func (h *liveHealth) effectiveStaleAfterLocked(options liveHealthOptions) time.Duration {
	if !h.background || options.interval >= liveHealthBackgroundInterval {
		return options.staleAfter
	}
	return 3*liveHealthBackgroundInterval + options.timeout
}

func (h *liveHealth) recordStaleDeadlineLocked(plan *healthPlan, record *healthRecord) time.Time {
	if record.checkedAt.IsZero() {
		return time.Time{}
	}
	deadline := record.checkedAt.Add(h.effectiveStaleAfterLocked(plan.options))
	if !h.background && record.wakeGraceUntil.After(deadline) {
		return record.wakeGraceUntil
	}
	return deadline
}

// SetScreenInteractive adjusts live health probe cadence for screen-off / Doze
// without restarting the core or failing closed on active healthy routes.
func SetScreenInteractive(interactive bool) {
	lifecycleMu.Lock()
	defer lifecycleMu.Unlock()
	background := !interactive
	liveHealthBackground.Store(background)
	if routingState != nil && routingState.health != nil {
		routingState.health.setBackground(background)
	}
}

func (h *liveHealth) setBackground(background bool) {
	h.mu.Lock()
	defer h.mu.Unlock()
	if h.background == background {
		return
	}
	prevBgStaleAfter := 3*liveHealthBackgroundInterval + h.options.timeout
	if h.plan != nil {
		if h.plan.options.interval >= liveHealthBackgroundInterval {
			prevBgStaleAfter = h.plan.options.staleAfter
		} else {
			prevBgStaleAfter = 3*liveHealthBackgroundInterval + h.plan.options.timeout
		}
	}
	h.background = background
	if h.plan == nil || h.failed {
		return
	}
	now := time.Now()
	interval := h.effectiveIntervalLocked(h.plan.options)
	for _, record := range h.plan.records {
		if !record.lastStarted.IsZero() {
			record.next = record.lastStarted.Add(interval)
		}
		if background {
			record.wakeGraceUntil = time.Time{}
		} else if record.state == "available" && !record.checkedAt.IsZero() {
			bgDeadline := record.checkedAt.Add(prevBgStaleAfter)
			awakeDeadline := record.checkedAt.Add(h.plan.options.staleAfter)
			if bgDeadline.After(now) && !awakeDeadline.After(now) {
				grace := now.Add(h.plan.options.staleAfter)
				if bgDeadline.Before(grace) {
					grace = bgDeadline
				}
				record.wakeGraceUntil = grace
			}
		}
	}
	h.publishLocked(now)
	h.signalLocked()
}

func (h *liveHealth) replace(plan *healthPlan) {
	h.mu.Lock()
	defer h.mu.Unlock()
	h.replaceLocked(plan)
}

func (h *liveHealth) replaceLocked(plan *healthPlan) {
	if h.plan != nil {
		for key, record := range h.plan.records {
			if plan.records[key] != record && record.cancel != nil {
				record.cancel()
			}
		}
	}
	if h.plan != nil && h.plan.options.interval != plan.options.interval {
		interval := h.effectiveIntervalLocked(plan.options)
		for _, record := range plan.records {
			if !record.lastStarted.IsZero() {
				record.next = record.lastStarted.Add(interval)
			}
			record.wakeGraceUntil = time.Time{}
		}
	}
	h.plan = plan
	h.failed = false
	h.publishLocked(time.Now())
	h.signalLocked()
}

func (h *liveHealth) publishLocked(now time.Time) {
	h.publishPlanLocked(h.plan, now)
}

func (h *liveHealth) publishPlanLocked(plan *healthPlan, now time.Time) {
	if plan == nil {
		return
	}
	for _, record := range plan.records {
		if record.state == "available" {
			deadline := h.recordStaleDeadlineLocked(plan, record)
			if !deadline.IsZero() && !now.Before(deadline) {
				record.state, record.recovering, record.successes = "checking", true, 0
				record.wakeGraceUntil = time.Time{}
				record.primaryFailure = healthProbeFailure{Kind: "stale"}
				record.fallbackFailure = healthProbeFailure{}
			}
		}
	}
	for _, group := range plan.groups {
		single := group.config.Strategy == "Select" || group.config.Strategy == "LeastPing"
		selected := -1
		if single {
			selected = group.preferredIndex()
		}
		previous := group.candidates.snapshot.Load()
		count := 0
		sameTags := previous != nil
		var expiry time.Time
		if !h.failed && h.ctx.Err() == nil {
			for i, record := range group.records {
				if record.state != "available" || (single && i != selected) {
					continue
				}
				if previous == nil || count >= len(previous.tags) || previous.tags[count] != group.tags[i] {
					sameTags = false
				}
				count++
				deadline := h.recordStaleDeadlineLocked(plan, record)
				if expiry.IsZero() || deadline.Before(expiry) {
					expiry = deadline
				}
				if single {
					break
				}
			}
		}
		sameTags = sameTags && count == len(previous.tags)
		if sameTags && previous.validUntil.Equal(expiry) {
			continue
		}
		var tags []string
		if sameTags {
			tags = previous.tags
		} else if count != 0 {
			tags = make([]string, 0, count)
			for i, record := range group.records {
				if record.state == "available" && (!single || i == selected) {
					tags = append(tags, group.tags[i])
					if single {
						break
					}
				}
			}
		}
		group.candidates.snapshot.Store(&healthCandidateSnapshot{tags: tags, validUntil: expiry})
	}
}

// A strict comparison retains configured priority when measured delays tie.
func (g *healthGroup) preferredIndex() int {
	if g.config.Strategy != "Select" && g.config.Strategy != "LeastPing" {
		return -1
	}
	selected := -1
	for i, record := range g.records {
		if record.state != "available" {
			continue
		}
		if g.config.Strategy == "Select" {
			return i
		}
		if record.delayMs >= 0 && (selected < 0 || record.delayMs < g.records[selected].delayMs) {
			selected = i
		}
	}
	return selected
}

func (h *liveHealth) start() {
	h.mu.Lock()
	defer h.mu.Unlock()
	if h.started {
		return
	}
	h.started = true
	for range h.options.concurrency {
		h.workers.Add(1)
		go h.worker()
	}
}

func (h *liveHealth) close() {
	h.mu.Lock()
	h.cancel()
	h.failed = true
	h.publishLocked(time.Now())
	h.signalLocked()
	h.mu.Unlock()
	h.workers.Wait()
}

func (h *liveHealth) probe(ctx context.Context, tag, probeURL string, timeout time.Duration) (result observatory.ProbeResult, failed bool) {
	defer func() {
		if recover() != nil {
			failed = true
		}
	}()
	return observatory.Probe(ctx, h.dispatcher, tag, probeURL, timeout), false
}

func probeFailure(ctx context.Context, reason string) healthProbeFailure {
	if status, ok := strings.CutPrefix(reason, "probe returned HTTP status "); ok &&
		len(status) >= 3 && (len(status) == 3 || status[3] == ' ') && status[0] >= '1' && status[0] <= '9' {
		if code, err := strconv.Atoi(status[:3]); err == nil {
			return healthProbeFailure{Kind: "http", HTTPStatus: code}
		}
	}
	if ctx.Err() == context.DeadlineExceeded {
		return healthProbeFailure{Kind: "timeout"}
	}
	// A transport read can return at the deadline before the context timer
	// publishes DeadlineExceeded. The elapsed request budget is authoritative.
	if deadline, ok := ctx.Deadline(); ok && !time.Now().Before(deadline) {
		return healthProbeFailure{Kind: "timeout"}
	}
	return healthProbeFailure{Kind: "connection"}
}

func (h *liveHealth) probeAttempt(ctx context.Context, tag, url string, timeout time.Duration) (observatory.ProbeResult, healthProbeFailure, bool) {
	// Set our deadline before Observatory's own timer so a timeout can be
	// classified without inspecting or publishing its raw connection errors.
	attempt, cancel := context.WithTimeout(ctx, timeout)
	defer cancel()
	result, panicked := h.probe(attempt, tag, url, timeout)
	if result.Alive || panicked {
		return result, healthProbeFailure{}, panicked
	}
	return result, probeFailure(attempt, result.LastErrorReason), false
}

func (h *liveHealth) probeRound(ctx context.Context, tag, primaryURL, fallbackURL string, timeout time.Duration) (healthRoundResult, bool) {
	result, primary, panicked := h.probeAttempt(ctx, tag, primaryURL, timeout)
	if result.Alive || panicked {
		return healthRoundResult{alive: result.Alive, delay: result.Delay}, panicked
	}
	if fallbackURL == "" || ctx.Err() != nil {
		return healthRoundResult{primary: primary}, false
	}
	result, fallback, panicked := h.probeAttempt(ctx, tag, fallbackURL, timeout)
	if result.Alive || panicked {
		return healthRoundResult{alive: result.Alive, delay: result.Delay}, panicked
	}
	return healthRoundResult{primary: primary, fallback: fallback}, false
}

func (h *liveHealth) worker() {
	defer h.workers.Done()
	for {
		h.mu.Lock()
		if h.ctx.Err() != nil {
			h.mu.Unlock()
			return
		}
		now := time.Now()
		h.publishLocked(now)
		var selected *healthRecord
		var next time.Time
		if h.plan != nil && !h.failed {
			for _, record := range h.plan.records {
				if record.state == "available" {
					expiry := h.recordStaleDeadlineLocked(h.plan, record)
					if !expiry.IsZero() && (next.IsZero() || expiry.Before(next)) {
						next = expiry
					}
				}
				if record.inFlight {
					continue
				}
				if !record.next.After(now) {
					if selected == nil || record.next.Before(selected.next) {
						selected = record
					}
				} else if next.IsZero() || record.next.Before(next) {
					next = record.next
				}
			}
		}
		if selected == nil {
			changed := h.changed
			h.mu.Unlock()
			if next.IsZero() {
				select {
				case <-h.ctx.Done():
					return
				case <-changed:
				}
			} else {
				timer := time.NewTimer(time.Until(next))
				select {
				case <-h.ctx.Done():
					timer.Stop()
					return
				case <-changed:
					timer.Stop()
				case <-timer.C:
				}
			}
			continue
		}
		probeCtx, cancel := context.WithCancel(h.ctx)
		selected.inFlight, selected.cancel = true, cancel
		options := h.plan.options
		interval := h.effectiveIntervalLocked(options)
		selected.lastStarted, selected.next = now, now.Add(interval)
		primaryURL, fallbackURL := h.plan.url, h.plan.fallbackURL
		h.mu.Unlock()
		result, failed := h.probeRound(probeCtx, selected.tag, primaryURL, fallbackURL, options.timeout)
		cancel()
		h.mu.Lock()
		selected.inFlight, selected.cancel = false, nil
		if h.ctx.Err() != nil {
			h.mu.Unlock()
			return
		}
		if h.plan != nil && h.plan.records[selected.key] == selected {
			if failed {
				h.failed = true
				h.publishLocked(time.Now())
				h.signalLocked()
				h.mu.Unlock()
				continue
			}
			interval := h.effectiveIntervalLocked(h.plan.options)
			selected.next = selected.lastStarted.Add(interval)
			finishedAt := time.Now()
			selected.checkedAt = finishedAt
			selected.wakeGraceUntil = time.Time{}
			selected.primaryFailure, selected.fallbackFailure = result.primary, result.fallback
			if result.alive {
				selected.delayMs = result.delay
				selected.failures = 0
				selected.successes++
				if selected.state == "available" || (!selected.recovering && selected.state == "checking") || selected.successes >= h.plan.options.recoveryThreshold {
					selected.state, selected.recovering = "available", false
				}
			} else {
				selected.successes = 0
				selected.failures++
				if selected.failures >= h.plan.options.failureThreshold {
					selected.state, selected.recovering = "unavailable", true
				}
			}
			h.publishLocked(finishedAt)
		}
		h.signalLocked()
		h.mu.Unlock()
	}
}

type liveHealthMemberStatus struct {
	ProfileID       int64              `json:"profileId"`
	Fingerprint     string             `json:"fingerprint"`
	State           string             `json:"state"`
	LastCheckedAt   int64              `json:"lastCheckedAt"`
	DelayMs         int64              `json:"delayMs"`
	PrimaryFailure  healthProbeFailure `json:"primaryFailure,omitzero"`
	FallbackFailure healthProbeFailure `json:"fallbackFailure,omitzero"`
}

type liveHealthGroupStatus struct {
	ID                 string                   `json:"id"`
	Strategy           string                   `json:"strategy"`
	SelectedProfileID  *int64                   `json:"selectedProfileId"`
	State              string                   `json:"state"`
	ActiveProfileID    *int64                   `json:"activeProfileId"`
	EligibleProfileIDs []int64                  `json:"eligibleProfileIds"`
	Members            []liveHealthMemberStatus `json:"members"`
}

// LiveRoutingStatus contains only configured identities and observations; never
// endpoint/config text, authentication data or raw probe diagnostics.
func LiveRoutingStatus() string {
	lifecycleMu.Lock()
	defer lifecycleMu.Unlock()
	status := struct {
		Running bool                    `json:"running"`
		Groups  []liveHealthGroupStatus `json:"groups"`
	}{Running: coreServer != nil, Groups: []liveHealthGroupStatus{}}
	if routingState != nil && routingState.health != nil {
		h := routingState.health
		h.mu.Lock()
		h.publishLocked(time.Now())
		if h.plan != nil {
			for _, group := range h.plan.groups {
				row := liveHealthGroupStatus{ID: group.config.ID, Strategy: group.config.Strategy, SelectedProfileID: group.config.SelectedProfileID, State: "unavailable", EligibleProfileIDs: []int64{}, Members: []liveHealthMemberStatus{}}
				checking := false
				preferred := group.preferredIndex()
				for i, record := range group.records {
					member := group.config.Members[i]
					checkedAt := int64(0)
					if !record.checkedAt.IsZero() {
						checkedAt = record.checkedAt.UnixMilli()
					}
					row.Members = append(row.Members, liveHealthMemberStatus{
						ProfileID: member.ProfileID, Fingerprint: member.Fingerprint, State: record.state,
						LastCheckedAt: checkedAt, DelayMs: record.delayMs,
						PrimaryFailure: record.primaryFailure, FallbackFailure: record.fallbackFailure,
					})
					checking = checking || record.state == "checking"
					if record.state == "available" && !h.failed && (group.config.Strategy != "LeastPing" || record.delayMs >= 0) {
						row.EligibleProfileIDs = append(row.EligibleProfileIDs, member.ProfileID)
						if i == preferred && (group.config.Strategy == "Select" || group.config.Strategy == "LeastPing") {
							id := member.ProfileID
							row.ActiveProfileID = &id
						}
					}
				}
				if h.failed {
					row.State = "error"
				} else if len(row.EligibleProfileIDs) != 0 {
					row.State = "available"
				} else if checking {
					row.State = "checking"
				}
				status.Groups = append(status.Groups, row)
			}
		}
		h.mu.Unlock()
	}
	// This concrete status contains only JSON-supported primitive fields.
	encoded, _ := json.Marshal(status)
	return string(encoded)
}
