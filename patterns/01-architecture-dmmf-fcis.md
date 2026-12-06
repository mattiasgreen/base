# 01 — Architecture: DMMF, FCIS & Hexagonal

Grounded in **Scott Wlaschin** (*Domain Modeling Made Functional*), **Gary Bernhardt** (*Functional Core, Imperative Shell*), **Alistair Cockburn** (*Hexagonal / Ports & Adapters*), and **Cory Benfield** (*Sans-I/O*).

---

## The Four Orthogonal Pillars

Each pillar governs one distinct architectural question with zero overlap:

| Question | Canonical Pattern | Concrete Rule |
| :--- | :--- | :--- |
| **1. Where does I/O live?** | **FCIS + Hexagonal** *(I/O at the Edges)* | Pure `core/` with zero I/O, clocks, randomness, or logging. Thin `shell/` interprets effects and wires narrow **Role Ports**. Driving Adapters (CLI, Web, TUI, tests) and Driven Adapters (`platform/`) sit strictly at the edge. |
| **2. How are domains isolated?** | **Bounded Contexts + Parse, Don't Validate** | Independent subdomains under `core/` have zero cross-imports; cross-domain coordination happens in `shell/`. Canonical vocabulary lives in `GLOSSARY.md`. Untrusted external input is parsed into valid domain types at the Anti-Corruption Layer (ACL). |
| **3. How are state & workflows modeled?** | **Algebraic Domain Modeling + Pure Effect Machines** | **Make Illegal States Unrepresentable** (sum/product ADTs, non-null by default, minimal optionals, `Secret<T>` / `Pii<T>` wrappers). Workflows return `Result<T, DomainError>` or run as pure state machines `(State, Event) -> (NextState, List<Effect>)`. |
| **4. How should operations behave?** | **Orthogonality + Minimalism** | Operations across subsystems are orthogonal with no hidden cross-effects (**CQS**: queries never mutate state). Avoid shallow pass-through wrappers and unused port methods. |

---

## Strict Layer Topology

Dependencies flow **strictly inward**:

```text
Driving Adapters (cli/, web/, tui/, api/, test harnesses)
        │
        ▼
Imperative Shell (shell/ + shell/ports/)   ◄─── Driven Adapters (platform/)
        │                                               │
        ▼                                               ▼
Functional Core  (core/<subdomain>/, core/common/) ◄────┘
```

- **`core/` (Functional Core):** Immutable data (sum types, product types, enums) and pure, total functions. Zero I/O, zero filesystem/network/process calls, zero ambient clocks or randomness, zero logging, zero framework or wire-format knowledge (**Persistence & Modality Ignorance**).
- **`shell/` (Humble Imperative Shell):** Zero domain conditionals, zero state transitions, zero scattered mutable domain fields. Strictly parses edge inputs → calls pure `core/` (`step(State, Event) -> (NextState, List<Effect>)`) → swaps the immutable `State` ref and executes `Effect`s via `shell/ports/` → renders output. Never depends on `platform/` or any Driving Adapter.
- **`shell/ports/` (Driven Ports):** Narrow, role-specific interfaces (*ISP / Fowler's Role Interfaces*) — e.g., `ClockPort`, `StateStore`, `HttpClient`, `ProcessRunner`. Inject only the exact ports each use case requires; never add port methods without an active caller.
- **`platform/` (Driven Adapters):** OS/network/storage implementations of `shell/ports/`. Normalizes nullable or throwing platform APIs before values enter `core/`.
- **Driving Adapters (`cli/`, `web/`, `tui/`, `api/`):** Humble Objects that parse input, invoke `shell/`, and render typed domain results, exit codes, or protocol responses.

---

## The Humble Shell Law (~100% Pure Core)

**Rule:** ~100% of business logic, branching decisions, validation rules, and state transitions live in `core/` (and `ui/core/` for interactive frontends). `shell/`, `platform/`, and all Driving Adapters (`cli/`, `web/shell/`, `tui/`, `api/`, framework extensions) are **Humble Objects** with **zero** domain conditionals, **zero** business calculations, and **zero** scattered mutable domain fields.

Any stateful workflow, retry/backoff policy, timeout, circuit breaker, or reconciliation loop is modeled in `core/` as a pure, deterministic transition function:

```text
step(State, Event) -> (NextState, List<Effect>)
```

- **Four permitted shell/adapter operations only:**
  1. **Parse** raw edge input (HTTP/TCP/CLI/UI/URL/env) into validated `core/` values or `Event`s.
  2. **Invoke** a pure `core/` function or `step(State, Event)`.
  3. **Swap & Interpret** — atomically swap a single reference to the immutable `core/` `State` snapshot (if stateful) and execute returned `Effect`s against `platform/` ports.
  4. **Render / Serialize** the typed `core/` result to wire/CLI/UI output.
- **No mutable domain state in `shell/`:** Never hold parallel `Map`s, counters, or boolean flags in `shell/` or adapters. Hold at most one thread-safe reference (`AtomicReference<State>` / synchronized holder) whose value is mutated *only* by replacing it with `NextState` from `core/`.
- **Two-Way Enforcement:** Keeping I/O out of `core/` is only half the boundary — also enforce an **Outward Humble Shell Guard** (stricter complexity ceiling + mutable field ban on `shell/` and adapters; see [04 — Mechanical Enforcement](04-mechanical-enforcement.md)).
- This makes **TLA+-style safety and liveness verification** trivial in Level 1 unit tests (see [03 — Testing & Verification](03-testing-and-verification.md) and [07 — Resilience](07-resilience.md)).

---

## Algebraic Domain Modeling & State-Space Reduction

Grounded in **David Harel** (*Statecharts*), **Moseley & Marks** (*Out of the Tar Pit*), and **Type Theory (Algebraic Cardinality)**:

1. **Collapse Products ($\times$) into Sums ($+$):** A flat record of $k$ independent booleans/optionals creates $2^k$ states (most illegal). Model domain states as **sum types** so the state space grows *additively* ($A + B + C$), carrying *only* the required, non-null fields valid in each state.
2. **Store Only Essential State (*Out of the Tar Pit*):** Never store derived/redundant fields (`filteredList`, `selectedCount`, `allSelected`, `isDirty`) that can be computed purely from essential state. If a field can be computed by a pure selector, delete it.
3. **Compose Hierarchically & Orthogonally (*Harel Statecharts*):**
   - **Hierarchical (nested) states:** Scope ephemeral child state *inside* its parent state variant (e.g., `Editing(Clean | Dirty | Saving)` vs. `Viewing`). Exiting the parent destroys child state by construction — zero forgotten resets.
   - **Orthogonal (parallel) regions:** Keep genuinely independent concerns in separate sub-machines so state space stays additive ($A + B$); merge interacting concerns into **one** machine so every interaction is explicit in one exhaustive match.
4. **The Anti-`if` Bug-Fix Law:** When a bug report says *"X happened while in state Y"*, do **not** reflexively patch it with another `if (!isY)` guard. Ask *"Why was state Y + event X even representable?"* and narrow the state space so the illegal state cannot be reached.
5. **Non-Null by Default, Minimal Optionals:** Never pass or return `null` in `core/`. Reserve optional/maybe types strictly for genuine key lookups or truly independent optional configuration attributes — never for encoding state variants or method parameters (*Rich Hickey's "Maybe Not"*).
6. **Explicit Errors (`Result<T, DomainError>`):** Return typed `Result` values for all expected domain and I/O failures (*Railway-Oriented Programming*). Reserve exceptions/panics strictly for programmer bugs and broken invariants.
7. **Domain Primitives & Confidentiality Tags:** Wrap constrained values in validated Domain Primitives (*Secure by Design*) and tag sensitive fields directly in `core/` with `Secret<T>` and `Pii<T>`. See [06 — Security](06-security.md).
8. **Ubiquitous Language:** Define canonical domain terms and banned synonyms in `GLOSSARY.md`; enforce banned synonyms mechanically via architecture tests.

---

## Precedence Over Generic Agent Skills

- **FCIS + Hexagonal is non-negotiable** (locked in `docs/adr/0001-fcis-hexagonal-dmmf.md`). Architecture review skills (such as `/improve-codebase-architecture`) may deepen modules *inside* `core/` or *inside* `platform/`, but must **never** collapse the `core/` ↔ `shell/` ↔ `platform/` boundary.
- **1 production adapter + 1 in-memory test fake = 2 real adapters.** Do not flag FCIS role ports as "hypothetical seams."
- **Algebraic idioms override OO smell baselines:** Pure functions over immutable data and exhaustive pattern matching / `switch` expressions on sum types are idiomatic DMMF, not Fowler's *Feature Envy* or *Repeated Switches* smells.
