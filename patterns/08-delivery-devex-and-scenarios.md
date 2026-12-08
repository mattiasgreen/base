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

## 3. Unified Scenario Slicing & Exploratory Handoff

Unify **Dual-World Scenarios** (`InMemoryWorld` + `RealTopologyWorld`) with **Scenario Slicing (`1..N`)** (the *Cucumber Explorer* pattern) so **one untouched scenario catalog powers four workflows with zero drift**:

| Mode | How It Executes | What It Eliminates |
| :--- | :--- | :--- |
| **1. Automated CI Suite** | Runs full scenarios (`1..End`) with teardown enabled (Ring 2–3). | Hand-maintained parallel test scripts. |
| **2. Exploratory State Workbench** | Executes a partial **Slice** (`1..N`) via **real domain/API transitions only** (never raw DB seeding), pauses with teardown disabled, and emits a **Handoff Card** (copyable IDs/artifacts + clickable `RouterPort` deep links) plus stateless 1-click teardown. | Tedious manual 10-step QA setup, drifting Postman/Bruno collections, and impossible DB-seeded states. |
| **3. Automated Demo & Media Capture** | Jumps to any Step $N$ in `InMemoryWorld` (instant, deterministic) or `RealTopologyWorld` to record browser/CLI screenshots, GIFs, or WebM walkthroughs automatically. | Manual re-recording of demos after UI changes. |
| **4. Living Documentation** | Captures deterministic Markdown/ANSI/JSON snapshots directly from scenario steps with CI freshness assertions. | Stale READMEs and outdated example payloads. |

**Core Invariant:** Always reach Step $N$ by replaying real transitions `1..N` (valid state by construction); reserve direct fixture hooks strictly for external actors outside the system under test.

---

## 4. Factory Control Plane (Tasks, Triggers & Brakes)

Align CI/CD with the software-factory **three-brake discipline**:
1. **Automated Checks (Rings 0a–3):** Every PR passes incremental lint, ArchUnit, contracts, tests, mutation testing, secret scanning, and commit linting automatically.
2. **Cold Automated Review:** A separate review run inspects the diff against `CODING_STANDARDS.md` and the originating spec.
3. **Human Review & Ratchet:** Humans review before merge; every escaped defect or surprise becomes a new counterexample test, ArchUnit rule, or linter ratchet in `base`.
