# 03 — Testing & Concentric Verification Rings

Grounded in **Kent Beck** (*TDD / Test Desiderata*), **Martin Fowler** (*Mocks Aren't Stubs*, *Practical Test Pyramid*, *Tolerant Reader*), **Steve Freeman & Nat Pryce** (*GOOS* — *"Don't mock types you don't own"*), **Gerard Meszaros** (*xUnit Test Patterns*), **Michael Feathers** (*The Wire Seam*), and **Gojko Adzic** (*Specification by Example*).

---

## 1. Two Orthogonal Testing Axes (Don't Conflate Scope With Speed)

Structure testing along **two orthogonal axes**:

1. **Axis 1 — The Test Pyramid (Scope, Abstraction & Audience):**
   - **Base — Code / Unit Tests (Many, Narrow, Technical):** Edge cases, malformed inputs (e.g., invalid UTF-8), boundary math, TLA+ statechart DST, ArchUnit, contract tests, and mutation-test assertions live in code (e.g., JUnit) where parameterization and deduplication are effortless. Audience: *engineers & compilers*.
   - **Peak — BDD / Gherkin Scenarios (Few, Rich, Domain-Level Journeys):** Reserved strictly for **canonical, multi-step user journeys** written in `GLOSSARY.md` domain language — zero low-level edge-case or UI-selector clutter. Because the peak stays curated and domain-pure, every BDD scenario doubles as living education, exploratory setup, and demo material with zero signal-to-noise problem. Audience: *engineers, QA, product, and new users/students*.
2. **Axis 2 — Execution Boundary & Feedback Speed (Levels 1–4 / Concentric Rings 0a–3):**
   - Orthogonal to scenario length: the **exact same** high-level BDD scenarios can execute sub-second in `InMemoryWorld` (Ring 1) *or* full-stack in `RealTopologyWorld` (Ring 3).

### The 4-Level Execution Boundary Spectrum

| Level | Scope | Mechanics | Rules & Anti-Patterns |
| :--- | :--- | :--- | :--- |
| **Level 1 — Pure Core** | `core/` functions, ADTs, state machines (`step(State, Event)`), pure UI `update(model, msg)` | Plain unit tests. Zero I/O, zero mocks, zero ambient clocks, sub-millisecond. | Data in, data out. Never write tautological assertions that recompute the implementation. |
| **Level 2 — Shell & Fakes** | `shell/` + `core/` end-to-end use cases wired to reusable **in-memory fakes** of `shell/ports/` | Unit tests with stateful in-memory port fakes (`InMemoryStateStore`, `ManualClock`). | **Zero spy/mock frameworks.** Don't mock types you don't own. |
| **Level 3 — Wire & Platform Seam** | Real OS processes, TCP sockets, filesystem, HTTP/RPC/messaging wire contracts | Focused `platform/` integration tests + **Wire Seam** simulators (configurable out-of-process / in-process wire doubles). | Tests real serialization, headers, timeouts, and L4/L7 chaos. Partition parallel tests via correlation IDs (`X-Correlation-Id`). |
| **Level 4 — Full Environment (*The Crossing Line*)** | Opaque proprietary algorithms, real DB locking, multi-node distributed transactions, full browser E2E | Containers / `RealTopologyWorld` / real browser automation. | **Never build a fake database inside a mock server** (*Greenspun's Tenth Rule*). Cross to Level 4 only when authentic internals are the subject under test. |

---

## 2. TLA+-Style Deterministic Simulation Testing in `core/`

Because stateful workflows, retries, timeouts, and circuit breakers live inside `core/` as pure `(State, Event) -> (NextState, List<Effect>)` machines, verify them with **state-space exploration / deterministic simulation** directly in Level 1 unit tests:

- **Safety Invariants** (*"bad things never happen"*): Assert across every reachable state (e.g., never `> N` concurrent in-flight effects; never emit I/O while `CircuitOpen`; never exceed `maxAttempts`; never overwrite newer state with a stale reply).
- **Liveness Properties** (*"good things eventually happen"*): Advance simulated `Tick` events from any reachable state and assert the machine eventually reaches a terminal or recovered state (zero deadlocks or stuck states).
- **Minimal Counterexample Traces:** When randomized or BFS event interleaving (timeouts, out-of-order replies, duplicate deliveries, crashes, cancellations) breaks an invariant, emit the exact `List<Event>` trace and promote it to a permanent regression test.
- **Payoff of State-Space Reduction:** Because hierarchical and orthogonal sum-type statecharts keep reachable states small (additive, not multiplicative), exhaustive BFS state-space verification finishes in milliseconds.

---

## 3. Dual-World Scenario Engine, Active Async & Verification Parity

- **Spec-to-Verification Parity Gate:** Every new user-facing control, endpoint, or state transition introduced in a PR must ship with at least one automated behavioral test exercising it (never ship new UI controls covered only by legacy tests). Browser E2E tests must fail automatically on any uncaught console error, page error, or 404 static asset (including subpath deployments).

- **Dual-World Scenario Engine:** Model end-to-end user journeys once as reusable **Scenarios** composed of **Steps** executing against a pluggable `ScenarioWorld` seam:
  - **`InMemoryWorld`:** Runs the real Driving Adapter → `shell/` → `core/` stack in-process against faithful stateful fakes (with configurable lag/faults) for sub-50ms scenario switching, scaling tests, interactive exploration, and deterministic doc/demo snapshots.
  - **`RealTopologyWorld`:** Runs the identical Scenarios against real OS processes, ports, and browsers in Ring 3.
  - Jump to Step $N$ by fast-forwarding Steps $1..N$ (valid state by construction); reserve direct fixture injection strictly for external actors outside the system.
- **Active Test-Driven Async (No Autonomous Mock Clocks):** Never put background timers or sleeps inside mock servers. Let the test driver actively stimulate async callbacks/events deterministically (*Self-Shunting*, Meszaros).
- **Producer Test Data Builders (No Rotting Fixtures):** Synthesize realistic payloads via fluent typed builders rather than copy-pasting giant static fixture dumps.

---

## 4. Concentric Verification Rings (Compile-Time Proof First, Smallest-Scope-First)

**Core Principle:** *The best test is the one you never have to write because the type system makes the bug unrepresentable.* Pushing state transitions, exhaustiveness, non-null, Domain Primitives, and `Secret<T>`/`Pii<T>` into the compiler turns incremental compilation into the fastest, highest-leverage verification ring — shrinking unit tests down to pure domain behavior and TLA+ invariants.

Always run the **tightest ring** that covers your edit, widening only at natural milestones. Minimize verbose build output during inner-loop work to avoid context bloat.

| Ring | Trigger | Scope & Target Time | What Runs |
| :--- | :--- | :--- | :--- |
| **Ring 0a — Incremental Compile / Typecheck** | Every edit | **Changed files only** (`< 1–3s`) | Incremental compiler + strict static type/null check (e.g., `compileJava` with Error Prone/NullAway, or frontend static typecheck) proving type, null, and ADT exhaustiveness invariants before any test runs. |
| **Ring 0b — Micro / TDD Test Loop** | TDD red-green step | **Single targeted test** (`< 2–5s`) | Single targeted unit/statechart test (or pure UI unit test when editing UI logic). |
| **Ring 1 — Fast Local Gate** | Feature slice or refactor complete | **Changed module + all static guardrails** (`2–11s`) | Full incremental lint (types, nullability, SAST, complexity/CPD, architecture tests, markup/style/docs contracts, formatting) + Level 1–2 tests (zero OS processes, sockets, or browsers). |
| **Ring 2 — Pre-Commit / Ticket Gate** | Ticket complete / ready to commit | **Cross-layer integration** (`10–30s`) | Level 3 `platform/` integration tests, zero-dep runtime smoke check (if applicable), and incremental **mutation testing on changed `core/` code**. |
| **Ring 3 — Pre-Merge / CI Gate** | PR open / merge to `main` | **Full E2E & cross-OS** (`1–5m`) | Level 4 `RealTopologyWorld`, browser E2E + runtime WCAG a11y + browser perf gates, full `core/` mutation testing, secret/CI scanning, cross-OS matrix. |

---

## 5. Mutation Testing Scoped Strictly to `core/`

- Line and branch coverage are trivially gamed by LLMs. **Mutation testing** injects small logic faults (`>` → `>=`, negated conditions, dropped returns) and verifies tests actually kill them.
- Scope strictly to `core/` with incremental history enabled. Because `core/` is 100% pure and sub-millisecond, mutation testing runs fast with near-zero noise.
- Never run mutation testing on `shell/`, `platform/`, or UI adapters. Target a pragmatic **~85% threshold** (or diff-scoped on changed `core/` modules) rather than chasing 100% on equivalent mutants.
