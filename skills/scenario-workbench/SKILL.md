---
name: scenario-workbench
description: "Retrofit or scaffold a Unified BDD Scenario Workbench (curated GLOSSARY.md-pure .feature peak + Dual-World seam + Cucumber Explorer) powering CI, interactive education, exploratory QA, and living docs/demos."
disable-model-invocation: true
---

# Unified BDD Scenario Workbench

Wire one curated, domain-pure BDD scenario catalog to power **CI verification**, **interactive education / resettable sandboxes**, **exploratory QA (`cucumber-explorer`)**, and **living docs / optional demos** — with zero test leakage into production `src/`.

## 1. Respect the 2-Axis Test Pyramid

- **Keep technical edge cases in JUnit (base):** Malformed UTF-8, boundary math, randomized TLA+ statechart DST, ArchUnit, contracts, and PITest mutant-killers stay in code tests.
- **Keep BDD `.feature` files curated & domain-pure (peak):** Author 5–15 canonical, multi-step user journeys strictly in `GLOSSARY.md` domain language. Never mention CSS selectors, raw HTTP/encoding edge cases, or internal implementation details in Gherkin.
- **Inverted ownership:** Scenarios never know whether they are being tested, taught, explored, or recorded. Consumers (CI, Explorer/Player, Docs Generator, Optional Recorder) select scenarios by name or domain tag (e.g., `@showcase`).

## 2. Wire the `ScenarioWorld` & `cucumber-explorer` Seam (JVM Stack)

1. **Zero leakage into `src/`:** Keep Cucumber, fakes, and `cucumber-explorer` strictly in test/workbench modules (`src/test/` or `e2e/scenarios/`), never on production runtime classpaths.
2. **Dual-World seam:**
   - **`InMemoryWorld` (Ring 1, `< 1s`):** Wires the real Driving Adapter → `shell/` → `core/` stack to faithful in-memory port fakes — powers fast CI, instant `1..N` jumping, and interactive education/sandboxes.
   - **`RealTopologyWorld` (Ring 3):** Runs the identical `.feature` files against real processes/ports/browsers.
3. **Drop-in `cucumber-explorer` wiring:**
   - Add `testImplementation("io.github.mattiasgreen:cucumber-explorer:<version>")` (and optional `cucumber-explorer-logback`).
   - Add one bridge hook exposing `ExplorerContext` (`RunParameter`, `Profile`, `Artifact` on the `Handoff Card`, and 1-line `Teardown` guard: skip teardown when exploratory).
   - Provide a single local launcher task (e.g., `./gradlew explorer` or `./<app> demo`) so any developer or student can clone → run in one command.

## 3. Living Docs, Live Player & Optional Media

- **Living Docs Freshness (PR CI):** Generate Markdown/ANSI transcripts or Step-Trace JSON (`[{ step, artifacts, stateSnapshot }]`) from `@showcase` scenarios and verify freshness in CI (`verifyDocsFreshness`).
- **Live Scenario Player (Zero Video Bloat):** Prefer driving the real UI live (locally via `InMemoryWorld` / `cucumber-explorer` Player Mode, or on static GitHub Pages via Step-Trace JSON rendered by the real Humble Renderer) with Play/Pause/Step/Speed/"Take Over Here"/Reset.
- **Optional Video/GIF Export:** Only when a static binary is needed (slides, social, README preview), point a generic recorder at selected `--tags=@showcase` scenarios (Frame-0 start, external `Given / When / Then` narration, zero bespoke `*VideoRecordingTest` classes). Host binaries via `release-and-media`, never in git history.
