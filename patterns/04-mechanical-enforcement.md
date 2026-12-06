# 04 — Mechanical Enforcement & Ratcheting

**Core Software Factory Principle:** Offload every deterministic rule from the LLM to fast, incremental mechanical gates. Keep repo `AGENTS.md` short and reserve `CODING_STANDARDS.md` strictly for judgement-call rules static tools cannot prove.

Concrete tool bindings for each capability live under `stacks/<stack-name>/` (e.g., [`stacks/jvm25-vanilla-es6/`](../stacks/jvm25-vanilla-es6/README.md)).

---

## 1. Required Enforcement Capabilities (Stack-Agnostic)

Every stack instantiation must bind a concrete, fast, incremental tool to each capability below:

| Capability | LLM Failure Mode Prevented | Target Ring |
| :--- | :--- | :--- |
| **1. Strict Static Types & Non-Null** | Null dereferences, unhandled sum-type variants, type drift across backend and frontend | Ring 0–1 |
| **2. Static Security & Defect Analysis (SAST)** | Injection/CRLF bugs, resource leaks, unsafe APIs, locale/encoding defects | Ring 1 |
| **3. Complexity & Copy-Paste Detection** | Bloated 150-line functions, deep nesting, dead code, copy-pasted helpers instead of shared primitives | Ring 1 |
| **4. Executable Architecture Guardrails** | Layer violations, I/O or clocks in `core/`, cross-subdomain imports, unused ports, banned Glossary synonyms, `Secret<T>`/`Pii<T>` misuse | Ring 1 |
| **5. Frontend Markup, Style & Contract Checks** | Broken HTML, duplicate IDs, bad ARIA, undefined CSS custom properties, stale DOM selector contracts, circular module imports | Ring 1 |
| **6. Documentation Integrity Checks** | Dead relative Markdown links, drifted file paths in `AGENTS.md`/`docs/`, duplicate ADR numbers | Ring 1 |
| **7. Deterministic Formatting** | Style debates and wasted tokens on whitespace (always run **after** semantics & defects pass) | Ring 1 |
| **8. Runtime Isolation Smoke Check** | Dev/test dependencies leaking into minimal or zero-dependency runtimes | Ring 2 |
| **9. Core-Scoped Mutation Testing** | Weak unit tests that achieve high coverage without asserting real domain behavior | Ring 2–3 |
| **10. Runtime Accessibility & Perf Gates** | WCAG regressions, DOM churn, layout reflows, heap leaks, long UI tasks | Ring 3 |
| **11. Secret & CI Config Scanning** | Committed credentials/tokens and broken CI workflow definitions | Pre-commit / Ring 3 |

---

## 2. Canonical Executable Architecture Rules

Regardless of language, the architecture test suite must verify bytecode/AST (not fragile regexes alone) for:

1. **FCIS Purity (`core/`):**
   - Zero dependencies on `shell/`, `platform/`, or Driving Adapters.
   - Zero dependencies on filesystem, network, OS process, ambient clock, ambient randomness, or logging APIs.
   - Immutable state only (no mutable fields or global state in `core/`).
2. **Hexagonal Layering:**
   - `shell/` depends only on `core/` and `shell/` (never `platform/` or Driving Adapters, never stdout/stderr).
   - `platform/` depends only on `shell/ports/` and `core/`.
   - Driving Adapters depend only on `shell/` and `core/` (never `platform/` directly, never each other).
3. **Bounded Context Isolation:**
   - Sibling subdomains under `core/` have zero cross-dependencies and zero cycles (allowing only an explicit shared kernel if needed).
4. **Algebraic Modeling & Explicit Errors:**
   - Ban optional/maybe types as method parameters in `core/`.
   - Ban throwing checked/expected domain exceptions from `core/` (use `Result<T, DomainError>`).
5. **Narrow Ports (Minimalism):**
   - Every method declared on a port interface in `shell/ports/` has at least one active caller in `shell/`.
6. **Ubiquitous Language (Glossary Guard):**
   - Parse avoided synonyms directly from `GLOSSARY.md` and fail if any public type name uses them.
7. **Type-Level Confidentiality (`Secret<T>` / `Pii<T>`):**
   - Ban calling `Secret.reveal()` from logging, diagnostics, or error-reporting modules.
   - Flag raw string fields in `core/` matching sensitive names (`*secret*`, `*token*`, `*password*`, `*apiKey*`, `*ssn*`, `*email*`) unless wrapped in `Secret<T>` or `Pii<T>`.
8. **Outward Humble Shell Guard (Two-Way Ratchet):**
   - Keeping I/O out of `core/` is only half the boundary; also prevent logic and mutable state from accumulating *outward* in `shell/` and Driving Adapters.
   - Enforce a **stricter complexity ceiling** (cognitive/cyclomatic complexity) on `shell/` and Driving Adapters than on `core/` (frozen via brownfield ratchet where legacy hotspots exist).
   - Ban mutable non-final domain fields in `shell/` and Driving Adapters (permitting at most a single immutable `State` holder such as `AtomicReference<State>` plus injected ports).

---

## 3. Brownfield Adoption: The Ratchet Pattern

When adopting these gates in an existing repository:
- Freeze pre-existing architecture/lint violations in a committed baseline (e.g., a freezing architecture rule) so **all new and modified code is 100% compliant from Day 1** while legacy debt burns down incrementally.
- Never weaken or disable a gate to make a PR pass; fix the violation or record an explicit ADR if a rule genuinely does not apply.

---

## 4. Ordering Rule: Semantics Before Polish

Always verify semantics and defects **before** running auto-formatters:
1. Compile, type-check, static security/defect analysis, complexity/CPD, architecture tests, contract tests, and unit tests.
2. Only once semantically green, apply or verify deterministic formatting.
