# 05 — Production Quality: Observability, Debuggability, Performance, Persistence & UX

Grounded in **Charity Majors, Liz Fong-Jones & George Miranda** (*Observability Engineering*), **Brendan Gregg** (*Systems Performance* — USE), **Tom Wilkie** (RED), **Google SRE** (Four Golden Signals), **OpenTelemetry / W3C Trace Context**, and **Core Web Vitals**.

~90% of observability, debuggability, and performance engineering is **universal across all surfaces** (Backend, Frontend, CLI, TUI, Mobile, Embedded/WASM) wired behind a narrow **`TelemetryPort`** (zero-dep local/JSON-event adapter in minimal runtimes; full OTel/Prometheus adapter in servers). Only thin edge mechanics differ by surface.

---

## 1. Build & Runtime Provenance Everywhere

Every surface must expose its exact **version + git commit SHA + build timestamp + runtime/OS** (CLI `--version`, HTTP `/api/version` or response header, subtle UI footer/corner badge, diagnostic bundle header) so operators and testers always know *exactly* which build is running.

---

## 2. Observability: Wide Events, Logs, Metrics & Distributed Traces

### Wide Structured Events (*Canonical Log Lines*) & Log Levels
- **FCIS Boundary Rule:** `core/` **never logs**. Emit loggable domain events or `EmitLog` effects from `core/`, and perform actual emission strictly in `shell/` and `platform/`.
- **One Wide Event per Unit of Work:** Instead of emitting 15 interleaved `INFO` lines per request, CLI command, background job, or UI action, emit **one Wide Structured Event** at completion carrying all high-cardinality context (`trace_id`, `span_id`, `operation`, `duration_ms`, `outcome`, `error_code`, `retry_count`, `queue_wait_ms`, `target_count`, `build_sha`, masked `user_id`).
- **Format & Safety:** Single-line structured output (JSON or `key=value`), mandatory CRLF (`\r`, `\n`) sanitization, and automatic redaction/masking via `Secret<T>` and `Pii<T>` (see [06 — Security](06-security.md)).
- **Canonical Level Contract:**
  - **`ERROR`:** Terminal failure or broken invariant requiring human/operator attention.
  - **`WARN`:** Recoverable anomaly, fallback taken, retry scheduled, saturation approaching, or drift detected.
  - **`INFO`:** Low-volume lifecycle events and Wide Structured Events (startup, shutdown, completed unit of work).
  - **`DEBUG`:** Diagnostic flow (branch decisions, port calls, timings, reconciled diffs) — off by default.
  - **`TRACE`:** Wire/payload-level detail, headers, raw frames — opt-in only, never enabled by default in production.
- **Runtime Control:** Expose a safe runtime log-level toggle on long-running services so operators can inspect live issues without restarting.

### Metrics Contract: RED + USE & Cardinality Guard
- **RED (every operation — HTTP, CLI, job, UI action):** **R**ate, **E**rrors (grouped by typed `DomainError.code`), and **D**uration (**histograms: p50, p95, p99** — *never averages*).
- **USE (every bounded resource — queues, pools, caches, memory, connections):** **U**tilization, **S**aturation (queue depth / wait time — directly surfacing margins per [07 — Resilience](07-resilience.md)), and **E**rrors.
- **Strict Cardinality Guard:** Never put unbounded values (user ID, request ID, raw URL with IDs, raw error message) into metric labels/dimensions. High-cardinality fields belong strictly in **Wide Events and Traces**.

### End-to-End Distributed Tracing (`traceparent`)
- **Originate at the Edge:** The Frontend/CLI/Driving Adapter originates the root W3C `traceparent` header on every user action or command.
- **Span per Port Boundary:** The backend extracts `traceparent` and records child spans for every `shell/` use-case and `platform/` I/O port call (attaching `Effect` kind, timeout, attempt #, queue wait, and typed error code).

---

## 3. Debuggability: Flight Recorder, Actionable Errors & Anonymized Replay

- **Fail-Loud Unhandled Capture:** Zero empty `catch` blocks, zero silent console-only errors, zero silent fallback to mock/stale data. Every unhandled failure surfaces visibly and records into the diagnostic ring-buffer.
- **Actionable Error Contracts (`DomainError`):** Standardize expected errors to `{ code, message, correlationId, retryable, remediationHint }` (canonical `GLOSSARY.md` domain terms in `core/`/`shell/`; modality/CLI/UI hints added at the edge — never bare `"Something went wrong"` or raw stack traces to users).
- **Always-On Flight Recorder & Seeded Deterministic Replay:** Never rely on *"turn on DEBUG and hope it reproduces."* Maintain an always-on, bounded in-memory flight recorder (backend ring-buffer / runtime flight recorder + frontend `Event` ring-buffer) capturing **PRNG seed + initial state + `List<Event>` + errors** scrubbed through `Secret<T>`/`Pii<T>`. Because `core/` is pure `(State, Event) -> (NextState, List<Effect>)`, **any exported bundle replays deterministically as a Level 1 unit test**.
- **1-Click Anonymized Diagnostic Bundle:** Exportable as a single self-contained report (**provenance + redacted state snapshot + last $N$ events + last $N$ errors**) passed through a centralized redaction filter stripping `Secret<T>`, auth headers, home directory paths/usernames, hostnames/IPs, query tokens, and raw PII.

---

## 4. Surface-Edge Matrix (What Actually Differs by Surface)

| Concern | Backend / Service / CLI Edge | Frontend / Browser / PWA Edge |
| :--- | :--- | :--- |
| **Unhandled Capture** | Top-level thread/process handler, non-zero exit codes, `stderr`, rotated log files | Global `error` + `unhandledrejection` handlers, visible non-blocking error toast/banner |
| **Lifecycle & Resume** | `SIGTERM`/`SIGINT` graceful → force shutdown, orphan cleanup, lease release | `visibilitychange`, `pagehide`/`pageshow`, mobile suspend/resume, online/offline, subpath asset parity |
| **Live Inspection** | Wide JSON events, runtime log-level toggle, `/api/diagnostics`, OTel/Prometheus, runtime flight recorder | Fail E2E on any `console.error`/`pageerror`/404, browser perf profiler, desktop + mobile viewport checks |
| **Debug & Replay** | Verbatim copy-pasteable CLI command echo + `InMemoryWorld` scenario replay | Addressable navigation (`RouterPort`) + 1-click **"Copy Anonymized Diagnostic Report"** |

---

## 5. Performance Engineering & Mechanical Budgets

Performance is verified mechanically against explicit budgets, not guessed:

- **Backend Budgets:**
  - **No $N+1$ / Serial I/O Amplification:** Assert bounded port-call counts and bounded-parallel execution in Level 2 `InMemoryWorld` scale scenarios (e.g., 40–100+ entities) so accidental $O(N)$ serial I/O or $O(N^2)$ logic fails Ring 1–2.
  - **Tail Latency & Headroom:** Track **p95/p99** latency (never averages), enforce cold-start budgets, and bound cache/journal memory with explicit eviction + headroom guards. Use dedicated microbenchmarks only for genuinely hot CPU paths.
- **Frontend Budgets (Ring 3 — Browser Performance & Leak Gates):**
  - **Interaction Responsiveness (INP / Frame Budget):** Every primary interaction produces visual feedback in `< 100ms` (ideal `< 16.6ms` / 60fps); zero synchronous main-thread tasks `> 50ms`.
  - **Bounded DOM & Reflows:** Automated browser perf tests assert bounded DOM node churn, layout reflows, and long tasks across view transitions and large-list renders, with an opt-in profiler flag.
  - **Repeat-Cycle Memory Leak Gate:** Opening/closing views, modals, or streams $N$ times (e.g., 20 cycles) must exhibit flat heap and flat DOM node counts (zero leaked listeners, timers, or stream handles).
  - **Asset & Startup Budget:** Enforce bounded total UI payload size and zero uncached waterfalls.

---

## 6. Persistence & Schema Evolution

- **Explicit Schema Version:** Every persisted state file and client storage entry carries an integer `schemaVersion`.
- **Atomic Writes:** Never overwrite persisted state in place. Write to a temp location/page, flush/sync, and atomically commit/rename.
- **Tolerant Reading & Corrupt-State Recovery:** Parse persisted state through the Anti-Corruption Layer; ignore unknown fields gracefully (*Tolerant Reader*) and recover cleanly from truncated/corrupt files or stale client storage schemas with a clear `WARN` log.

---

## 7. Accessibility (a11y) & UX Craft

- **Semantic Controls & Keyboard Navigation:** Use native interactive controls, landmarks, and labels; every primary workflow must be keyboard-accessible with visible focus states.
- **Automated WCAG Gate:** Run automated WCAG accessibility checks in Ring 3 with zero critical/serious violations.
- **Visual Ergonomics:** Low-glare contrast hierarchy suitable for multi-hour sessions; progressive disclosure driven by engine-projected visibility states; zero blocking alerts/confirms.
- **Deterministic Clocks & Bounded Concurrency:** Always inject `ClockPort` (never ambient wall clocks in logic); bound blocking I/O concurrency explicitly.
