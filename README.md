# base — Software Factory Architecture & Standards

> **TL;DR**
> - **Architecture *(Stack-Agnostic)*:** Domain Modeling Made Functional (Wlaschin) + **FCIS** + **Hexagonal** + **The Humble Shell Law (~100% Pure Core)** — shells/adapters are Humble Objects with zero domain conditionals or scattered mutable state, delegating to **Sans-I/O** pure effect machines `(State, Event) -> (NextState, List<Effect>)` for TLA+-style reasoning. **State-Space Reduction** via **Harel Statecharts** (hierarchical + orthogonal sub-machines), **Essential vs. Derived State** (*Out of the Tar Pit*), **Algebraic Cardinality** (collapse products $\times$ into sums $+$), and the **Anti-`if` Bug-Fix Law**. **Bounded Contexts**, **Ubiquitous Language** (`GLOSSARY.md`), **Parse, Don't Validate**, **`Secret<T>` / `Pii<T>`** domain wrappers, and **Orthogonality / CQS**.
> - **Presentation & UI *(Surface-Agnostic: Web, TUI, CLI, Native iOS/Android)*:** **Single Domain Authority** (authoritative server lifecycle `QUEUED|RUNNING`, zero client shadow timers), **3-Layer Synthesis** (Native Platform Layout + Pure `ui/core/` Page-Scoped Statecharts + Humble Renderer), **4-Bucket UI State Placement**, **`RemoteData`**, and **Addressable Navigation (`RouterPort`)**.
> - **Testing & Verification *(2 Orthogonal Axes)*:** **Test Pyramid** (many narrow code/JUnit tests for edge cases, TLA+ DST, ArchUnit, contracts & core mutation testing; **few curated `GLOSSARY.md`-pure BDD scenarios** at the peak) $\times$ **Concentric Verification Rings (0a–3)** (**Compile-Time Proof First** → single test → `fastCheck` → integration/`core/` mutation → full E2E), **4-Level Execution Boundary Spectrum**, and **Spec-to-Verification Parity**.
> - **Mechanical Enforcement:** Offload every deterministic check from the LLM (static types & nullability, SAST/defect analysis, complexity & copy-paste detection, two-way bytecode/AST architecture tests, markup/style/docs contracts, formatter post-semantics, mutation testing, secret/CI scanning) with **brownfield ratcheting**.
> - **Quality, Observability, Security & Resilience:** **Golden Path** behind `TelemetryPort` across all surfaces (build/git provenance, **Wide Structured Events**, **RED + USE** metrics with strict cardinality guard, end-to-end W3C `traceparent` tracing, always-on flight recorder + seeded deterministic replay + 1-click anonymized diagnostic bundle, actionable `DomainError` contracts, I/O-amplification/p99/INP/memory-leak/WCAG budgets), **Secure by Design** Domain Primitives + **OWASP ASVS** + **STRIDE**, and Resilience split into **Robustness & Rebound** (*Release It!*, AWS Builders' Library, *DDIA*, *Chaos Engineering*) + **Graceful Extensibility & Sustained Adaptability** (`resilienceinsoftware.org`).
> - **Primary Reference Stack ([`stacks/jvm25-vanilla-es6/`](stacks/jvm25-vanilla-es6/)):** **100% JVM / Gradle (Zero NPM)** — Java 25 (optional zero-dep **JEP 458**) + **Pure Vanilla ES6** + **ArchUnit** + **Error Prone / NullAway** + **SpotBugs / FindSecBugs** + **PMD / CPD** + **Google Closure Compiler** (`--checks_only`) + **W3C Nu HTML Validator** + **Spotless** + **PITest** + **Playwright + `axe-core` + CDP**.
> - **Delivery, DevEx & Unified BDD Workbench:** Enforced **Conventional Commits** + automated SemVer/`release-please` (never hand-edit `CHANGELOG.md`), reproducible builds, checksum verification/SBOM, Gitleaks/`actionlint`, and **One Curated BDD Catalog → Four Workflows** via Dual-World (`InMemoryWorld` / `RealTopologyWorld`) + Scenario Slicing (`1..N`): (1) **CI verification**, (2) **interactive education & resettable sandboxes** (jump to Step $N$, explore, "Take Over Here", reset in ms — zero rotting tutorials), (3) **exploratory QA workbenches** (*Cucumber Explorer* Handoff Cards + stateless teardown), and (4) **auto-generated Playwright demos & living docs**.
> - **Agent Factory:** Keep repo `AGENTS.md` short and authoritative; **compose (don't fork)** Matt Pocock's workflow skills with explicit repo precedence (`docs/adr/0001` + `CODING_STANDARDS.md`).

---

## Layering: Universal Principles vs. Stack Instantiations

`base` separates **language- and platform-agnostic principles** (`patterns/`) from **concrete toolchain instantiations** (`stacks/`):

```text
patterns/   ← Universal architecture, testing, security, resilience, and quality contracts
    │
    ▼  instantiated by
stacks/     ← Concrete language/runtime/linter bindings + starter templates
    ├── jvm25-vanilla-es6/   (Primary reference stack: JDK 25 + Gradle + Vanilla ES6 + Closure Compiler)
    └── <future-stack>/      (e.g., rust/, go/, deno-es6/ — same patterns/, different tools)
```

| Path | Role |
| :--- | :--- |
| [`patterns/`](patterns/) | Canonical, stack-agnostic standards (the source of truth). |
| [`stacks/jvm25-vanilla-es6/`](stacks/jvm25-vanilla-es6/) | Reference stack mapping every capability in `patterns/` to JDK 25 + Gradle + Vanilla ES6 + Closure Compiler + ArchUnit, including starter `templates/`. |
| [`blueprints/`](blueprints/jvm25-vanilla-es6/README.md) | Executable, benchmarked stack build configs, ArchUnit rule suites, TLA+ simulation tests, and contract tests. |
| [`skills/`](skills/) | Custom agent skills (`bootstrap-factory-stack`, `adopt-factory-stack`, `frontend-vanilla-es6`, `scenario-workbench`, `release-and-media`) layered alongside Matt Pocock's workflow skills. |

---

## Universal Pattern Catalog (`patterns/`)

1. [01 — Architecture: DMMF, FCIS & Hexagonal](patterns/01-architecture-dmmf-fcis.md)
2. [02 — Frontend: MVU, Explicit UI State & URL Addressability](patterns/02-frontend-mvu-and-state.md)
3. [03 — Testing & Concentric Verification Rings](patterns/03-testing-and-verification.md)
4. [04 — Mechanical Enforcement & Ratcheting](patterns/04-mechanical-enforcement.md)
5. [05 — Production Quality: Logging, Diagnostics, Performance & UX](patterns/05-production-quality.md)
6. [06 — Security: Secure by Design, OWASP ASVS & Supply Chain](patterns/06-security.md)
7. [07 — Resilience: Formal State Machines & Resilience Engineering](patterns/07-resilience.md)
8. [08 — Delivery, Release Engineering, DevEx & Scenario Workbenches](patterns/08-delivery-devex-and-scenarios.md)

---

## Adopting `base` in Other Antigravity Projects

**Recommended (Repo-Local & Version-Pinned):** Install skills directly into each project's `.agents/skills/` and pin the exact `mattiasgreen/base` commit SHA in `skills-lock.json` so every clone and CI runner gets the exact same version.

Paste one of these prompts into a fresh Antigravity session in any repository:

- **New project (Greenfield):**
  > Install the skills from `https://github.com/mattiasgreen/base` into `.agents/skills/` (pinning the commit SHA in `skills-lock.json`), then follow `bootstrap-factory-stack` to set up this repository.
- **Existing project (Brownfield Retrofit):**
  > Install the skills from `https://github.com/mattiasgreen/base` into `.agents/skills/` (pinning the commit SHA in `skills-lock.json`), then follow `adopt-factory-stack` to audit this repo and adopt any missing guardrails as a ratchet.
- **Updating later (Delta Sync):**
  > Update the `mattiasgreen/base` skills in `.agents/skills/` and `skills-lock.json` to the latest `main`, diff `mattiasgreen/base` from our previously pinned SHA to `HEAD`, and propose any new rules or linters to adopt.

*(Optional global install: `base` also includes a root [`plugin.json`](plugin.json) if you prefer installing it globally under `$HOME\.gemini\config\plugins\factory-base`.)*

### Greenfield (New Project)
1. Pick a stack under `stacks/` (default: [`stacks/jvm25-vanilla-es6/`](stacks/jvm25-vanilla-es6/)) and instantiate its `templates/` (`AGENTS.md`, `CODING_STANDARDS.md`, `GLOSSARY.md`, `docs/adr/0001-fcis-hexagonal-dmmf.md`).
2. Wire the stack's mechanical gates so Ring 1 passes on Day 0 before writing the first feature.
3. Install Matt Pocock's workflow skills (excluding stack-mismatched setup skills) alongside `base` skills; rely on repo `AGENTS.md`, `CODING_STANDARDS.md`, and `docs/adr/0001` for precedence.

### Brownfield (Existing Project)
1. Audit the repo against `patterns/01..07` and the chosen `stacks/<name>/` checklist.
2. Adopt **as a ratchet**: freeze legacy architecture/lint violations in a baseline while enforcing 100% compliance on all new and modified code, burning down legacy debt over time.
3. Whenever a PR review or `/retro` uncovers a recurring failure mode, promote the rule into `base` once and roll it out.
