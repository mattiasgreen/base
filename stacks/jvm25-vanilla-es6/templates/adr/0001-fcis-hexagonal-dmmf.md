---
status: accepted
---

# 0001 — Functional Core, Imperative Shell (FCIS), Hexagonal Ports & DMMF

## Decision

This repository adopts **Domain Modeling Made Functional (DMMF)** combined with **Functional Core, Imperative Shell (FCIS)** and **Hexagonal Architecture (Ports & Adapters)** as its non-negotiable macro-architecture:

1. **Pure Functional Core (`core/`):** Immutable algebraic data types (`sealed interface` + `record`, zero `null`, minimal `Optional`) and pure, total functions. Zero I/O, zero ambient clocks or randomness, zero logging, zero framework or modality coupling.
2. **Minimal Imperative Shell (`shell/` + `shell/ports/`):** Stateful workflows, retries, timeouts, and circuit breakers are modeled in `core/` as pure effect machines `step(State, Event) -> (NextState, List<Effect>)`. `shell/` acts as a thin effect interpreter and use-case coordinator over narrow role-specific ports.
3. **Edges (`platform/`, `cli/`, `web/`, `tui/`):** Driven Adapters (`platform/`) implement `shell/ports/` and normalize untrusted/nullable platform APIs; Driving Adapters (`cli/`, `web/`, `tui/`) parse untrusted inputs into validated Domain Primitives (*Parse, Don't Validate*) and render typed results.
4. **Decoupled Bounded Contexts:** Independent subdomains under `core/` never cross-import; cross-domain coordination lives in `shell/`.

## Considered Options

- **Classic layered MVC / stateful service classes:** Fast to start, but mixes I/O, clocks, and business rules, forcing Mockito/container-heavy tests and making exhaustive state-space reasoning impossible.
- **Collapsing `core/` + `shell/` + `platform/` into stateful "deep modules":** Reduces file count, but destroys pure Level 1 unit testability, TLA+-style deterministic simulation, and modality independence (CLI/Web/TUI sharing one core).
- **FCIS + Hexagonal + DMMF (chosen):** Maximizes determinism, sub-second testability, TLA+-style invariant verification, and compile-time/ArchUnit safety.

## Consequences

- All layer boundaries, `core/` purity, immutability, Glossary terminology, and `Secret<T>`/`Pii<T>` confidentiality rules are enforced mechanically by ArchUnit in Ring 1.
- Architecture review skills (e.g., `/improve-codebase-architecture`) may deepen modules *within* `core/` or *within* `platform/`, but must **not** propose collapsing the `core/` ↔ `shell/` ↔ `platform/` boundary.
- Every `shell/ports/` interface has at least two real adapters (production `platform/` adapter + reusable in-memory test fake), so FCIS ports are real seams, not speculative abstractions.
