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
- **`shell/` (Imperative Shell):** Modality-agnostic effect interpreter and use-case coordinator. Depends on `core/` only; never depends on `platform/` or any Driving Adapter.
- **`shell/ports/` (Driven Ports):** Narrow, role-specific interfaces (*ISP / Fowler's Role Interfaces*) — e.g., `ClockPort`, `StateStore`, `HttpClient`, `ProcessRunner`. Inject only the exact ports each use case requires; never add port methods without an active caller.
- **`platform/` (Driven Adapters):** OS/network/storage implementations of `shell/ports/`. Normalizes nullable or throwing platform APIs before values enter `core/`.
- **Driving Adapters (`cli/`, `web/`, `tui/`, `api/`):** Thin frontends that parse input, invoke `shell/`, and render typed domain results, exit codes, or protocol responses.

---

## Shrinking the Shell: Pure Effect State Machines (*Sans-I/O*)

Push as much control flow as possible **out of `shell/` and into `core/`**. Any stateful workflow, retry/backoff policy, timeout, circuit breaker, or reconciliation loop is modeled as a pure, deterministic transition function:

```text
step(State, Event) -> (NextState, List<Effect>)
```

- `State`, `Event`, and `Effect` are immutable sum types.
- `shell/` becomes a minimal **Effect Interpreter** that executes `Effect`s against `platform/` ports and feeds outcomes back as `Event`s.
- This enables **TLA+-style safety and liveness verification** directly in unit tests (see [03 — Testing & Verification](03-testing-and-verification.md) and [07 — Resilience](07-resilience.md)).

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
