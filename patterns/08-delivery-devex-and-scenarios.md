# 08 — Delivery, Release Engineering, DevEx & Scenario Workbenches

Stack-agnostic standards for shipping, verifying, exploring, and demonstrating software coming out of the factory. Concrete CI/build bindings live under `stacks/` and `blueprints/`.

---

## 1. Release Engineering & Supply Chain Provenance

- **Enforced Conventional Commits:** Mechanically validate PR titles and/or commit messages against the Conventional Commits specification (`feat:`, `fix:`, `chore:`, `docs:`, `refactor:`, `test:`, `feat!:`) in CI.
- **Automated SemVer & Changelogs:** Drive semantic version bumps, release PRs, tags, and changelogs automatically from Conventional Commits (e.g., `release-please`). **Never hand-edit `CHANGELOG.md`.**
- **Reproducible Builds:** Normalize archive timestamps and file ordering so identical inputs produce byte-identical build artifacts across machines and OSes.
- **Dependency Checksum Verification & SBOM:** Minimize runtime dependencies first (zero-dep runtimes eliminate most supply-chain risk). For remaining build/library dependencies, verify artifact checksums/lockfiles, emit a standard SBOM (e.g., CycloneDX) on release, and attach build provenance/attestations where published.
- **CI & Secret Hygiene:** Run secret scanning (e.g., Gitleaks) and CI workflow linting (e.g., `actionlint`) on every PR.

---

## 2. DevEx & Living Documentation

- **Clone → One Command Offline Dev Loop:** Any contributor or agent must be able to clone the repo and run Ring 1 verification or explore the live app locally with a single command — zero manual setup, zero tribal knowledge, and zero external infrastructure required (via `InMemoryWorld` / Demo Mode).
- **Zero Stale Planning Docs:** Never maintain hand-edited `TODO.md` or `ROADMAP.md` files that rot. Canonical truth lives exclusively in:
  1. `GLOSSARY.md` (domain vocabulary),
  2. `docs/adr/` (hard-to-reverse decisions),
  3. The ticket tracker (active work), and
  4. Executable specs/scenarios (behavior).
- **Executable Doc Freshness:** Generate CLI/UI demo transcripts, screenshots, and API examples from real scenario runs and verify freshness mechanically in CI so docs never drift from behavior.

---

## 3. Unified BDD Scenario Workbench (Testing, Education, Exploratory QA & Auto-Demos)

Because our **Test Pyramid** keeps low-level edge cases in code tests (base) and reserves **BDD scenarios** strictly for curated, `GLOSSARY.md`-pure domain journeys (peak) — and runs them against a pluggable `ScenarioWorld` seam (`InMemoryWorld` + `RealTopologyWorld`) with **Scenario Slicing (`1..N`)** — **one untouched BDD catalog powers four workflows with zero drift and zero signal-to-noise clutter**:

| Mode | World & Pacing | What It Powers & Eliminates |
| :--- | :--- | :--- |
| **1. Automated CI Suite** | `InMemoryWorld` (Ring 1, `< 1s`) + `RealTopologyWorld` (Ring 3), teardown enabled | Fast + production-faithful regression verification from one source of truth. |
| **2. Interactive Education & Resettable Sandbox** | `InMemoryWorld` (instant jump/reset) or companion launcher, step-by-step narration + **"Take Over Here"** | Replaces empty-screen onboarding and rotting hand-written tutorials: students step through `Given → When → Then`, **jump freely to Step $N$**, explore (even into valid-but-dead-end learning states), and **reset cleanly to Step $N$** in milliseconds. |
| **3. Exploratory QA Workbench (*Cucumber Explorer*)** | `RealTopologyWorld`, fast-forward slice `1..N` via real API/domain transitions, teardown paused | Eliminates 10-step manual QA setup, drifting Postman/Bruno collections, and impossible DB-seeded states; emits a **Handoff Card** (copyable artifacts + clickable `RouterPort` deep links) and stateless 1-click teardown. |
| **4. Automated Demos & Living Docs** | `InMemoryWorld` or `RealTopologyWorld` + browser automation (e.g., Playwright) | Automatically generates fresh release GIFs, WebM walkthroughs, annotated screenshots, and Markdown/ANSI doc snapshots (with CI freshness checks) — never re-recorded by hand. |

**Core Invariants:**
- **Domain intent only:** Scenarios speak strictly in `GLOSSARY.md` terms (never CSS selectors, raw HTTP/UTF-8 edge cases, or implementation internals).
- **Valid states by construction:** Always reach Step $N$ by replaying real transitions `1..N`; reserve direct fixture hooks strictly for external actors outside the system under test.
- **Zero production runtime leakage:** Keep Cucumber, Playwright, and fake worlds strictly outside production `src/` (delivered via companion dev/demo launchers or build-time generated demo assets).

---

## 4. Factory Control Plane (Tasks, Triggers & Brakes)

Align CI/CD with the software-factory **three-brake discipline**:
1. **Automated Checks (Rings 0a–3):** Every PR passes incremental lint, ArchUnit, contracts, tests, mutation testing, secret scanning, and commit linting automatically.
2. **Cold Automated Review:** A separate review run inspects the diff against `CODING_STANDARDS.md` and the originating spec.
3. **Human Review & Ratchet:** Humans review before merge; every escaped defect or surprise becomes a new counterexample test, ArchUnit rule, or linter ratchet in `base`.
