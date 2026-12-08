# Blueprint: `jvm25-vanilla-es6`

Executable, configuration-cache-clean reference project implementing the full [`jvm25-vanilla-es6`](../../stacks/jvm25-vanilla-es6/README.md) stack on **JDK 25 + Gradle (Zero NPM)**.

## Included Skeleton

- **`src/app/core/common/`:** `Result<T, E>`, `DomainError`, `Secret<T>`, `Pii<T>`.
- **`src/app/core/retry/`:** `RetryMachine` — pure Sans-I/O effect state machine `step(State, Event) -> (NextState, List<Effect>)`.
- **`src/app/shell/` + `shell/ports/`:** Minimal `RetryExecutor` effect interpreter + narrow `ClockPort` and `ActionPort`.
- **`src/app/platform/` + `cli/`:** `SystemClock` + JEP 458 `Main` entry point.
- **`web/`:** Pure Vanilla ES6 MVU (`core/model.js`, `shell/dom.js`, `app.js`, `index.html`, `styles.css`) checked by Closure Compiler (`--checks_only`) and W3C Nu HTML Validator.
- **`test/app/`:**
  - `ArchitectureRulesTest.java` — ArchUnit suite (FCIS purity, Hexagonal layers, Bounded Context cycles, immutability, no `Optional` params, no checked exceptions, narrow ports, `Secret<T>`/`Pii<T>` guard, dynamic `GLOSSARY.md` synonym guard).
  - `ContractRulesTest.java` — ES6 `web/core/` purity, blocking dialog ban, CSS `var(--*)` resolution, DOM ID contract, W3C Nu HTML validation.
  - `RetryMachineSimulationTest.java` — TLA+-style Safety + Liveness + counterexample trace simulation test.
- **`.github/workflows/`:** Executable CI (`ci.yml` — Ring 0a–2 + Gitleaks + `actionlint`), Conventional Commits enforcement (`commit-lint.yml`), and automated SemVer/changelog releases (`release-please.yml`), paired with reproducible Gradle archive settings in `build.gradle.kts`.

## Verification Commands

```powershell
# Ring 0 — Single-file Java edit
gradle unitTest --tests "app.core.retry.RetryMachineSimulationTest" -q --console=plain

# Ring 0 — Single-file Web JS edit
gradle lintWebJs unitTest --tests "app.ContractRulesTest" -q --console=plain

# Ring 1 — Full fast local gate (Error Prone/NullAway, SpotBugs/FindSecBugs, PMD, Closure, Spotless, ArchUnit, Contracts, Level 1-2 tests)
gradle fastCheck -q --console=plain

# Ring 2 — Adds JEP 458 empty-classpath smoke check + core-scoped PITest mutation testing
gradle check pitest -q --console=plain
```

## Measured Inner-Loop Benchmarks (Windows 11, JDK 25.0.5 LTS, Gradle 9.4.1)

Measured with warm Gradle daemon, configuration cache (`org.gradle.configuration-cache=true`), build cache, and parallel execution enabled:

| Loop / Scenario | Command | Result | Wall Clock |
| :--- | :--- | :--- | :--- |
| **Ring 1 (No-op UP-TO-DATE)** | `gradle fastCheck -q --console=plain` | PASS | **1.60s** |
| **Ring 0 (1 Java edit)** | `gradle unitTest --tests "...RetryMachineSimulationTest"` | PASS | **5.85s** *(includes incremental `javac` + Error Prone + NullAway)* |
| **Ring 0 (1 Web JS edit)** | `gradle lintWebJs -q --console=plain` | PASS | **8.64s** *(spawns `JavaExec`; see optimization note below)* |
| **Ring 1 (1 Java edit)** | `gradle fastCheck -q --console=plain` | PASS | **11.20s** *(Error Prone/NullAway + SpotBugs 4.10.5/FindSecBugs + PMD 7.13.0 + ArchUnit + Nu HTML + TLA+ DST + Spotless; `lintWebJs` skipped `UP-TO-DATE`)* |
| **Ring 2 (Core PITest 1.30.2)** | `gradle pitest -q --console=plain` | PASS (86% killed) | **14.16s** *(4s mutation analysis + Gradle/compile overhead)* |

### Inner-Loop Speed Notes
- **Closure Compiler (`lintWebJs`) optimization:** Currently runs via `JavaExec` (~6s of JVM cold-start + classloading per JS edit). Moving it to a Gradle `WorkerExecutor` (`classLoaderIsolation`) keeps Closure Compiler warm inside the Gradle daemon and cuts warm `lintWebJs` down to ~1–2s.
- **JDK 25 bytecode v69 compatibility:** Pin **SpotBugs `4.10.5+`** and **PITest `1.30.2+`**; older default versions crash with `Unsupported class file major version 69`.
- **Windows Spotless speed & hygiene:** Set `lineEndings = LineEnding.UNIX` so Spotless never hits `GitAttributesLineEndings` / network `.gitconfig` paths.

