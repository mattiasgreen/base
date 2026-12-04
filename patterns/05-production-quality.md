# 05 — Production Quality: Logging, Diagnostics, Performance, Persistence & UX

Cross-cutting operational defaults expected in every production-grade repository, independent of language or runtime.

---

## 1. Structured Logging & Strict Level Semantics

- **FCIS Boundary Rule:** `core/` **never logs**. Emit loggable domain events or `EmitLog` effects from `core/`, and perform actual logging strictly in `shell/` and `platform/`.
- **Format:** Single-line structured output (JSON or `key=value`) carrying a correlation ID (`x-correlation-id` / W3C `traceparent` / session ID). Always sanitize CRLF (`\r`, `\n`) on dynamic inputs before logging.
- **Zero Secrets / Masked PII:** Never log raw secrets or unmasked PII. Domain types tagged with `Secret<T>` and `Pii<T>` enforce redaction/masking automatically (see [06 — Security](06-security.md)).
- **Canonical Level Contract:**
  - **`ERROR`:** Terminal failure or broken invariant requiring human/operator attention.
  - **`WARN`:** Recoverable anomaly, fallback taken, retry scheduled, saturation approaching, or drift detected.
  - **`INFO`:** Low-volume lifecycle and workflow outcomes (startup, shutdown, command/request summary, reconciliation result).
  - **`DEBUG`:** Diagnostic flow (branch decisions, port calls, timings, reconciled diffs) — off by default.
  - **`TRACE`:** Wire/payload-level detail, headers, raw frames — opt-in only, never enabled by default in production.
- **Runtime Control:** Where long-running services exist, expose a safe runtime log-level toggle so operators can inspect live issues without restarting.

---

## 2. Error Reporting & Anonymized Diagnostic Bundles

Every backend and frontend should support generating a **self-contained, anonymized diagnostic report** ready to attach to a bug ticket:

- **Backend:** Capture app/OS/runtime provenance, a bounded recent session/error ring-buffer, and sanitized config shape. Pass all output through a **centralized Redaction/Anonymization filter** stripping `Secret<T>`, auth headers, home directory paths/usernames, hostnames/IPs, and raw PII.
- **Frontend:** Register global unhandled error / unhandled rejection handlers plus a bounded ring-buffer of recent MVU message types (excluding sensitive payloads) and `RemoteData` failures. Provide a 1-click **"Copy Anonymized Diagnostic Report"** action that strips tokens, query secrets, and payloads.

---

## 3. Performance Testing & Budgets

Performance is verified mechanically, not guessed:

- **Backend:**
  - Include deterministic scale scenarios in `InMemoryWorld` (e.g., 100+ entities) to catch $O(N^2)$ regressions in Ring 1–2.
  - Enforce explicit memory/headroom bounds on caches and journals (bounded eviction + headroom guard).
  - Use dedicated microbenchmarks only for genuinely hot CPU paths.
- **Frontend (Ring 3 — Browser Performance Gate):**
  - Run automated browser performance tests asserting bounded **DOM node churn**, **layout reflows**, **heap growth**, and **long tasks (`> 50ms`)** across view transitions and large-list renders.
  - Support an opt-in profiler flag for diagnosing regressions.

---

## 4. Persistence & Schema Evolution

- **Explicit Schema Version:** Every persisted state file and client storage entry carries an integer `schemaVersion`.
- **Atomic File Writes:** Never overwrite state files in place. Write to a sibling temp file, flush/sync to disk, and atomically rename.
- **Tolerant Reading & Corrupt-State Recovery:** Parse persisted state through the Anti-Corruption Layer; ignore unknown fields gracefully (*Tolerant Reader*) and recover cleanly from truncated/corrupt files or stale client storage schemas with a clear `WARN` log.

---

## 5. Accessibility (a11y) & UX Craft

- **Semantic Markup & Keyboard Navigation:** Use native interactive controls, landmarks, and labels; every primary workflow must be keyboard-accessible with visible focus states.
- **Automated WCAG Gate:** Run automated WCAG accessibility checks in Ring 3 with zero critical/serious violations.
- **Visual Ergonomics:** Low-glare contrast hierarchy suitable for multi-hour developer sessions; progressive disclosure driven by engine-projected visibility states; zero blocking browser alerts/confirms.
- **Deterministic Clocks & Bounded Concurrency:** Always inject `ClockPort` (never ambient wall clocks in logic); bound blocking I/O concurrency explicitly.
