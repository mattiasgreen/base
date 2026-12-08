# Stack: `jvm25-vanilla-es6` (100% JVM / Gradle — Zero NPM)

Primary reference instantiation of [`patterns/01..07`](../../patterns/) using **one single dev toolchain (JDK 25 + Gradle)** with **zero `npm`, zero Node, zero `package.json`, zero `node_modules`, and zero JS bundlers**.

---

## 1. Runtime & Language Defaults

- **Backend:** Java 25 LTS (`record`, `sealed interface`, exhaustive `switch`, virtual threads).
  - For CLIs and standalone utilities: **Zero-Dependency JEP 458 Source Launch** (`src/` uses 100% JDK 25 stdlib; Gradle + linters + ArchUnit live strictly in the dev/verification toolchain).
  - For libraries/extensions: minimal runtime dependencies, explicit SPI boundaries.
- **Frontend:** **Pure Vanilla ES6 Modules** (`<script type="module">`, native `import`/`export`), semantic HTML5, modern CSS (Grid, Flexbox, `@container`, `:has()`, custom properties, `<dialog>`, `<details>`). 100% air-gapped capable, zero external CDNs.
  - Authoring & Closure JSDoc single source of truth: [`skills/frontend-vanilla-es6/SKILL.md`](../../skills/frontend-vanilla-es6/SKILL.md).

---

## 2. Mechanical Enforcement Binding

Maps every capability from [`patterns/04-mechanical-enforcement.md`](../../patterns/04-mechanical-enforcement.md) to its concrete Gradle/JVM tool:

| Universal Capability | Concrete Tool (100% JVM / Gradle) | Ring |
| :--- | :--- | :--- |
| **Static Types & Non-Null (Java)** | `javac` (JDK 25) + **Error Prone + NullAway** *(zero runtime deps)* | Ring 0–1 |
| **Static Types & Lint (ES6)** | **Google Closure Compiler** (`com.google.javascript:closure-compiler` in isolated `jsLint` config, `--checks_only`, `--language_in=ECMASCRIPT_NEXT`, `--module_resolution=BROWSER`, `--warning_level=VERBOSE`, `--jscomp_error=checkVars,checkTypes,moduleLoad,duplicate,const`) | Ring 0–1 |
| **SAST & Bytecode Defects** | **SpotBugs `4.10.5` + FindSecBugs** (`ignoreFailures = false`, run *before* formatting; `4.10.5+` required for JDK 25 bytecode v69) | Ring 1 |
| **Complexity & Copy-Paste** | **PMD `7.13.0` + CPD** *(Java complexity/dead-code + Java & JS copy-paste detection)* | Ring 1 |
| **Architecture Guardrails** | **ArchUnit `1.4.1`** (`archunit-junit5`) — FCIS purity, Hexagonal layers, Bounded Contexts, immutability, no `Optional` params, no checked exceptions in `core/`, narrow ports, `GLOSSARY.md` synonym guard, `Secret<T>`/`Pii<T>` enforcement (`FreezingArchRule` for brownfield ratchets) | Ring 1 |
| **Markup, CSS, DOM & Docs Contracts** | **W3C Nu HTML Validator** (`nu.validator:validator`) + **JUnit Contract Tests** (ES6 import graph & `web/core/` global ban, `:root` CSS `var(--*)` check, `index.html` DOM ID contract, Markdown relative links & unique sequential ADR numbers) | Ring 1 |
| **Deterministic Formatting** | **Spotless `8.11.0`** (`LineEnding.UNIX`, Java + web whitespace/newline rules; always applied **after** semantics & defect gates pass) | Ring 1 |
| **Runtime Isolation** | **`:verifyJep458`** *(empty-classpath smoke check when targeting JEP 458)* | Ring 2 |
| **Core-Scoped Mutation Testing** | **PITest `1.30.2`** (`info.solidsoft.pitest`, scoped strictly to `..core..`; `1.30.2+` required for JDK 25 bytecode v69) | Ring 2–3 |
| **BDD Workbench & Live Scenario Player** | **Cucumber-JVM + [`cucumber-explorer`](https://github.com/mattiasgreen/hybrid)** (`io.github.mattiasgreen:cucumber-explorer` — `Catalog`, `Slice 1..N`, `Handoff Card`, `Teardown` guard, Live Player & Step-Trace export; see [`skills/scenario-workbench/SKILL.md`](../../skills/scenario-workbench/SKILL.md)) | Ring 1–3 / Dev |
| **Browser E2E, a11y & Perf** | **Playwright (Java)** + **`axe-core`** (`com.deque.html.axe-core:playwright`) + **CDP perf profiler** | Ring 3 |
| **Secrets & CI Hygiene** | **Gitleaks** + **actionlint** | Pre-commit / Ring 3 |

*Intentionally skipped:* **Checkstyle** (redundant with Spotless + PMD + ArchUnit).

---

## 3. Concentric Verification Ring Commands

Always pass `-q --console=plain` in inner-loop commands:

| Ring | Trigger | Command |
| :--- | :--- | :--- |
| **Ring 0** | Every edit / TDD step | Java: `./gradlew test --tests "ClassName.methodName" -q --console=plain`<br>Web JS: `./gradlew lintWebJs test --tests "UiModuleUnitTest" -q --console=plain` |
| **Ring 1** | Feature slice / refactor done | `./gradlew fastCheck -q --console=plain` *(incremental `lint` + Level 1–2 unit/shell/ArchUnit/contract tests; zero OS processes/sockets/browsers)* |
| **Ring 2** | Ticket complete / pre-commit | `./gradlew check -q --console=plain` *(adds Level 3 `platform/` integration, `:verifyJep458`, incremental `..core..` PITest)* |
| **Ring 3** | PR open / pre-merge | `./gradlew outerLoop -q --console=plain` *(adds Level 4 `RealTopologyWorld`, Playwright E2E + `axe-core` + CDP perf gates, full `..core..` PITest)* |

---

## 4. Starter Templates

- [`templates/AGENTS.md.template`](templates/AGENTS.md.template)
- [`templates/CODING_STANDARDS.md.template`](templates/CODING_STANDARDS.md.template)
- [`templates/GLOSSARY.md.template`](templates/GLOSSARY.md.template)
- [`templates/adr/0001-fcis-hexagonal-dmmf.md`](templates/adr/0001-fcis-hexagonal-dmmf.md)
