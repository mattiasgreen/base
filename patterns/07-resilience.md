# 07 — Resilience: Formal State Machines & Resilience Engineering

Grounded in two complementary bodies of work that must **never be conflated**:

1. **Formal Robustness & Rebound (Inside the Design Envelope):** **Michael Nygard** (*Release It!*), **AWS Builders' Library**, **Martin Kleppmann** (*Designing Data-Intensive Applications*), **Leslie Lamport** (*TLA+*), and **Casey Rosenthal** (*Principles of Chaos Engineering*).
2. **Resilience Engineering (At & Beyond the Design Envelope):** **Resilience in Software Foundation** (`resilienceinsoftware.org`) — **Dr. David Woods**, **Richard Cook**, **Erik Hollnagel**, **Sidney Dekker**, **Lisanne Bainbridge**, and **John Allspaw**.

> **Core Distinction:**
> **Robustness** is surviving *known, anticipated* failure modes within your design envelope.
> **Resilience** is how the *socio-technical system* (software + operators + agents) adapts when pushed **to and beyond** its design envelope by *unknown unknowns*.

---

## Part A — Robustness & Rebound (Inside the Design Envelope)

### 1. Pull Resilience Logic Into `core/` (TLA+-Style Pure Effect Machines)
Never scatter retries, backoff, timeouts, circuit breakers, or multi-step coordination across imperative `while` loops and mutable fields in `shell/`. Model them in `core/` as pure, deterministic state machines:

```text
step(State, Event) -> (NextState, List<Effect>)
```

- `shell/` becomes a minimal **Effect Interpreter** executing `Effect`s against `platform/` ports and feeding results back as `Event`s.
- Verify **Safety** (*"bad things never happen"*) and **Liveness** (*"eventually recovers or terminates — no stuck states"*) via Deterministic Simulation Testing over arbitrary event interleavings, capturing minimal counterexample traces (see [03 — Testing & Verification](03-testing-and-verification.md)).

### 2. Stability Patterns (*Release It!* & *AWS Builders' Library*)
- **Explicit Timeouts Everywhere:** Every I/O port (HTTP, socket, DB, OS process, lock) requires a bounded timeout — zero unbounded waits. Measure elapsed time with a monotonic `ClockPort`, never wall-clock time.
- **Bounded Resources & Backpressure:** Every queue, worker pool, concurrency limit, cache, buffer, and log/payload reader must be explicitly bounded. Prefer explicit backpressure or load shedding over unbounded memory growth.
- **Idempotency & Jittered Retries:** Retry *only* transient, idempotent operations using **exponential backoff + full jitter** and a strict attempt/time budget — never blind retries that trigger retry storms.
- **Circuit Breakers & Fail Fast:** Stop hammering unhealthy downstreams; transition cleanly to `CircuitOpen` / `Degraded` and return a typed `DomainError`.
- **Crash-Safe Persistence (*DDIA*):** Atomic writes (`write temp -> fsync -> atomic rename`), versioned schemas, tolerant readers, and corrupt-state recovery.
- **Clean Lifecycle & Shutdown:** Structured resource cleanup, graceful SIGTERM/SIGINT handling, orphan process cleanup, zero leaked sockets or file descriptors.
- **Chaos Verification:** Mechanically inject latency, drops, TCP resets, HTTP 503 storms, and process crashes in Level 2 (`InMemoryWorld`) and Level 3 (wire-seam chaos).

---

## Part B — Graceful Extensibility & Sustained Adaptability (`resilienceinsoftware.org`)

Following **David Woods's Four Concepts of Resilience** (*Robustness, Rebound, Graceful Extensibility, Sustained Adaptability*):

### 3. Graceful Extensibility (Surviving Novel Surprises)
When real-world load or failure pushes a system **beyond** its anticipated limits, prevent brittle cliff-edge collapse by designing for **operator visibility and maneuverability**:

- **Surface Margins & Saturation (Not Just Binary `UP`/`DOWN`):** Expose how close the system is to saturation *before* it collapses — queue depth, pool utilization, retry/backoff rates, circuit-breaker state, memory headroom, and configuration/gateway drift.
- **Explainable State:** Surface *why* the system is in its current state (e.g., drift diff, failing dependency, conflict owner, verbatim diagnostic command) rather than opaque error codes.
- **Safe Operator Escape Hatches:** Provide low-friction runtime interventions that do not require code edits or restarts — runtime log-level control, manual reconcile/drain/park actions, capability-probed degraded modes, and 1-click anonymized diagnostic bundles.

### 4. Sustained Adaptability (Socio-Technical System & Software Factory)
Humans are the primary creators of safety and adaptability, not "the weakest link":

- **Anti-Brittle Automation (*Ironies of Automation*, Bainbridge):** More automation concentrates human effort on the hardest, rarest surprises. In the software factory, **cap every autonomous agent loop**, forbid silent retry spirals, and make **human re-entry cheap and high-context** (clear state, exact diff, exact trace).
- **Learning from Incidents (Resist *Distancing Through Differencing*, Cook & Woods):** Treat every real incident or unexpected failure as a signal about systemic margins — never dismiss it as "one-off human/LLM error." Feed every surprise back into:
  1. A permanent **counterexample trace test** in `core/`,
  2. A new **mechanical linter / architecture ratchet** in `base`, and
  3. Sharper **saturation / margin visibility** so the next surprise is seen earlier.
