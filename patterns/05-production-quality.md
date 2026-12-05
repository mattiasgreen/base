# 05 — Production Quality: Golden Path for Debuggability, Observability, Diagnostics, Performance & UX

Cross-cutting operational defaults expected in every production-grade repository, independent of language or runtime. ~90% of debuggability, observability, and error reporting is **universal across all surfaces**; only thin edge mechanics differ between Backend/CLI and Frontend/PWA.

---

## 1. Build & Runtime Provenance Everywhere

Every surface must expose its exact **version + git commit SHA + build timestamp + runtime/OS** (CLI `--version`, HTTP `/api/version` or header, subtle UI footer/corner badge, diagnostic bundle header) so operators and testers always know *exactly* which build is running.

---

## 2. Structured, Correlated Logging & Strict Level Semantics

- **FCIS Boundary Rule:** `core/` **never logs**. Emit loggable domain events or `EmitLog` effects from `core/`, and perform actual logging strictly in `shell/` and `platform/`.
- **End-to-End Correlation:** Propagate one correlation/operation ID (`x-correlation-id` / W3C `traceparent`) across every hop: UI action → API/stream → `shell/` → `platform/` → logs & error reports.
- **Format:** Single-line structured output (JSON or `key=value`) with mandatory CRLF (`\r`, `\n`) sanitization on dynamic inputs.
- **Zero Secrets / Masked PII:** Never log raw secrets or unmasked PII. Domain types tagged with `Secret<T>` and `Pii<T>` enforce redaction/masking automatically (see [06 — Security](06-security.md)).
- **Canonical Level Contract:**
  - **`ERROR`:** Terminal failure or broken invariant requiring human/operator attention.
  - **`WARN`:** Recoverable anomaly, fallback taken, retry scheduled, saturation approaching, or drift detected.
  - **`INFO`:** Low-volume lifecycle and workflow outcomes (startup, shutdown, command/request summary, reconciliation result).
  - **`DEBUG`:** Diagnostic flow (branch decisions, port calls, timings, reconciled diffs) — off by default.
  - **`TRACE`:** Wire/payload-level detail, headers, raw frames — opt-in only, never enabled by default in production.
- **Runtime Control:** Where long-running services exist, expose a safe runtime log-level toggle so operators can inspect live issues without restarting.

---

## 3. Replayable Event Ring-Buffer, Fail-Loud Capture & Anonymized Diagnostic Bundles

- **Fail-Loud Unhandled Capture:** Zero empty `catch` blocks, zero silent console-only errors, zero silent fallback to mock/stale data. Every unhandled error surfaces visibly to the user/operator and records into the diagnostic ring-buffer.
- **Replayable Event Ring-Buffer:** Every surface maintains a bounded in-memory ring-buffer of recent `(Event/Msg, Timestamp, Error)` entries scrubbed through `Secret<T>` / `Pii<T>`. Because `core/` is a pure `(State, Event) -> (NextState, List<Effect>)` machine, **any exported diagnostic bundle can be replayed directly as a deterministic Level 1 unit test**.
- **1-Click Anonymized Diagnostic Bundle:** Exportable as a single self-contained report (**provenance + redacted state snapshot + last $N$ events + last $N$ errors**) passed through a centralized redaction filter stripping `Secret<T>`, auth headers, home directory paths/usernames, hostnames/IPs, query tokens, and raw PII.

---

## 4. Surface-Edge Matrix (What Actually Differs by Surface)

| Concern | Backend / Service / CLI Edge | Frontend / Browser / PWA Edge |
| :--- | :--- | :--- |
| **Unhandled Capture** | Top-level thread/process handler, non-zero exit codes, `stderr`, rotated log files | Global `error` + `unhandledrejection` handlers, visible non-blocking error toast/banner |
| **Lifecycle & Resume** | `SIGTERM`/`SIGINT` graceful → force shutdown, orphan cleanup, lease release | `visibilitychange`, `pagehide`/`pageshow`, mobile suspend/resume, online/offline, subpath asset parity |
| **Live Inspection** | Structured JSON logs, runtime log-level endpoint, `/api/diagnostics`, OTel/Prometheus | Fail E2E on any `console.error`/`pageerror`/404, browser perf profiler, desktop + mobile viewport checks |
| **Debug & Replay** | Verbatim copy-pasteable CLI command echo + `InMemoryWorld` scenario replay | URL-addressable state (`RouterPort`) + 1-click **"Copy Anonymized Diagnostic Report"** |

---

## 5. Performance Testing & Budgets

Performance is verified mechanically, not guessed:

- **Backend:**
  - Include deterministic scale scenarios in `InMemoryWorld` (e.g., 100+ entities) to catch $O(N^2)$ regressions in Ring 1–2.
  - Enforce explicit memory/headroom bounds on caches and journals (bounded eviction + headroom guard).
  - Use dedicated microbenchmarks only for genuinely hot CPU paths.
- **Frontend (Ring 3 — Browser Performance Gate):**
  - Run automated browser performance tests asserting bounded **DOM node churn**, **layout reflows**, **heap growth**, and **long tasks (`> 50ms`)** across view transitions and large-list renders.
  - Support an opt-in profiler flag for diagnosing regressions.

---

## 6. Persistence & Schema Evolution

- **Explicit Schema Version:** Every persisted state file and client storage entry carries an integer `schemaVersion`.
- **Atomic File Writes:** Never overwrite state files in place. Write to a sibling temp file, flush/sync to disk, and atomically rename.
- **Tolerant Reading & Corrupt-State Recovery:** Parse persisted state through the Anti-Corruption Layer; ignore unknown fields gracefully (*Tolerant Reader*) and recover cleanly from truncated/corrupt files or stale client storage schemas with a clear `WARN` log.

---

## 7. Accessibility (a11y) & UX Craft

- **Semantic Markup & Keyboard Navigation:** Use native interactive controls, landmarks, and labels; every primary workflow must be keyboard-accessible with visible focus states.
- **Automated WCAG Gate:** Run automated WCAG accessibility checks in Ring 3 with zero critical/serious violations.
- **Visual Ergonomics:** Low-glare contrast hierarchy suitable for multi-hour developer sessions; progressive disclosure driven by engine-projected visibility states; zero blocking browser alerts/confirms.
- **Deterministic Clocks & Bounded Concurrency:** Always inject `ClockPort` (never ambient wall clocks in logic); bound blocking I/O concurrency explicitly.
