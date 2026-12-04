# Stacks — Concrete Instantiations of `patterns/`

The universal principles in [`patterns/`](../patterns/) are **language-, OS-, and runtime-agnostic**. Each directory under `stacks/` binds those abstract contracts to a concrete toolchain, linter suite, and set of starter templates.

---

## Cross-Stack Portability Matrix

How the exact same `patterns/01..07` invariants instantiate across radically different targets:

| Universal Capability | `jvm25-vanilla-es6` *(Active)* | `rust-embedded-unikernel` *(e.g., Arduino / `no_std`)* | `wasm-cloudflare-worker` *(Edge WASM)* | `pwa-mobile-wrapper` *(Android/iOS WebView)* |
| :--- | :--- | :--- | :--- | :--- |
| **Pure `core/` + ADTs** | Java 25 `sealed interface` + `record` (zero I/O) | `#![no_std]` Rust crate (`enum` + `struct`, zero alloc/HAL) | Pure Rust `core` crate compiled to `wasm32` | Pure ES6 (or WASM) MVU `update(model, msg)` |
| **Shell & Driven Ports** | `shell/ports/` interfaces → `platform/` OS/HTTP adapters | Event loop → `embedded-hal` GPIO/SPI/UART/Timer traits | Worker entrypoint → `FetchPort`, `KvPort`, `D1Port`, `ClockPort` | Shell runtime → `RouterPort`, `StoragePort`, `NativeBridgePort` |
| **Static Types & Non-Null** | `javac` + Error Prone + NullAway · Closure Compiler (`web/`) | `rustc` (`Option`/`Result`, zero `null`) | `rustc` + `wasm-bindgen` / WIT interface types | Closure Compiler (`--checks_only`) or `rustc` (if WASM) |
| **SAST, Complexity & Arch Guardrails** | SpotBugs/FindSecBugs + PMD/CPD + **ArchUnit** | `clippy::pedantic` + `cargo-deny` + Cargo crate-graph (`core` has zero HAL deps) | `clippy` + `cargo-deny` + Cargo crate-graph | Closure Compiler + JS/HTML/CSS/DOM contract tests + CSP |
| **Mutation Testing (`core/`)** | **PITest** (`..core..`) | `cargo-mutants` (host `x86_64` on `core` crate) | `cargo-mutants` (host on `core` crate) | Core-scoped mutation tests on `engine/` |
| **TLA+ DST & Level 1–2** | JUnit 5 state-space explorer + `InMemoryWorld` | Host-side `proptest` / DST over `(State, Event)` before flashing MCU | Host-side `proptest` / DST + Miniflare (Level 3) | Pure ES6/WASM state-machine tests + Playwright (Level 3–4) |
| **Crash-Safe Persistence** | Atomic temp-file + `fsync` + rename + `schemaVersion` | Double-buffered flash/EEPROM pages + CRC + `schemaVersion` | Idempotent KV/Durable Object transactions + `schemaVersion` | Versioned IndexedDB/`localStorage` + offline outbox + corrupt-state recovery |
| **Security & Margins** | `Secret<T>`/`Pii<T>`, `127.0.0.1` + `Origin`/`Host`, CSP | `zeroize` + `secrecy::Secret`, watchdog timer, static stack/buffer bounds | `secrecy::Secret`, strict CPU/memory wall limits, signed webhooks | `NativeBridgePort` allowlist, strict CSP, OS keystore, suspend/resume lifecycle |

---

## Available Stacks

- **[`jvm25-vanilla-es6/`](jvm25-vanilla-es6/README.md)** *(Primary Reference Stack)* — 100% JVM / Gradle (Zero NPM): Java 25 (optional JEP 458 zero-dep runtime) + Pure Vanilla ES6 + Google Closure Compiler + ArchUnit + Error Prone/NullAway + SpotBugs/FindSecBugs + PMD/CPD + W3C Nu HTML Validator + Spotless + PITest + Playwright/`axe-core`/CDP.
