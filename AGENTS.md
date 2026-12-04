# AGENTS.md

Rules for maintaining `base` itself.

## Purpose & Layering

- `base` is the canonical source of truth for architectural patterns, stack instantiations, mechanical enforcement blueprints, and software-factory skills.
- **Strict Layering:**
  - `patterns/` must remain **100% language-, runtime-, and tool-agnostic**. Never hardcode Java, Gradle, ArchUnit, Closure Compiler, or ES6 specifics into `patterns/`.
  - Concrete tool bindings, language idioms, and starter templates belong strictly under `stacks/<stack-name>/` (e.g., `stacks/jvm25-vanilla-es6/`).
- Keep every document **terse, idiomatic, and non-overlapping**.

## Division of Labor

1. **Mechanical over prose:** Whenever a rule can be enforced deterministically, declare the abstract capability in [`patterns/04-mechanical-enforcement.md`](patterns/04-mechanical-enforcement.md) and bind the concrete tool in `stacks/<stack-name>/`.
2. **Compose, don't fork:** Never fork Matt Pocock's upstream workflow skills (`software-factory`, `domain-modeling`, `tdd`, `code-review`, `implement`, `grilling`, etc.). Express architectural precedence through stack templates (`AGENTS.md.template`, `CODING_STANDARDS.md.template`, `adr/0001-fcis-hexagonal-dmmf.md`).
3. **Minimal-dependency bias:** Every stack instantiation should favor zero- or minimal-dependency runtimes and single-toolchain dev loops.

## Editing Guidelines

- Use canonical industry terminology (DMMF, FCIS, Hexagonal / Ports & Adapters, Sans-I/O, MVU, `RemoteData`, Bounded Contexts, Orthogonality / CQS, Secure by Design, Resilience Engineering).
- Keep all internal Markdown links relative and valid.
- When updating a core preference in `patterns/`, check whether `README.md` (TL;DR) and `stacks/*/templates/` need a matching update so they never drift.
