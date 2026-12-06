# 02 — Presentation & UI Architecture (Surface-Agnostic)

All user-facing surfaces — **Web (HTML/CSS/ES6)**, **TUI**, **CLI**, **Native Mobile (iOS SwiftUI / Android Compose)**, and **Embedded Displays** — inherit the exact same four DMMF/FCIS pillars and **The Humble Shell Law** from [01 — Architecture](01-architecture-dmmf-fcis.md). Concrete platform/DOM bindings live under `stacks/` and `skills/`.

---

## 1. Single Domain Authority (Thin Driving Adapter vs. Local Core)

Choose one clear authority model per application:

- **Backend-Backed UI (Default when a backend exists):**
  - The UI is strictly a **Driving Adapter**. **Never** duplicate backend domain rules, validation logic, or state transitions on the client.
  - The backend projects ready-to-render domain and visibility state (including full async lifecycle states: `QUEUED | RUNNING | SUCCEEDED | FAILED | CANCELLED`); the UI owns *only* ephemeral presentation state and maps user actions 1:1 to backend commands.
- **Local-First / Client-Only App (e.g., offline games, standalone editors, embedded tools):**
  - The client owns a pure **Functional Core** (`core/` or `engine/`) completely decoupled from UI framework globals, rendering APIs, network, storage, and ambient clocks via narrow ports (`ClockPort`, `StoragePort`).

---

## 2. The 3-Layer Presentation Synthesis (All Surfaces)

Compose three non-overlapping layers so presentation logic stays pure without fighting the host platform:

1. **Native Platform Layout & Widget State *(Evicted from `core/`)*:**
   Let the host platform natively own layout, responsive breakpoints, focus rings, scrollbars, accordions, modal backdrops/Escape handling, and safe areas (e.g., HTML5 `<dialog>`/`<details>` + CSS Grid/`@container`/`:has()`/`--col-w` on Web; SwiftUI/Compose layout & sheets on Mobile; terminal resize/scrollback on TUI; TTY width/`NO_COLOR` on CLI).
   - **Rule:** *If the native platform/layout system can own it declaratively, application state must not track it.*
2. **Pure Presentation Core (`ui/core/`) — *Humble Shell Law*:**
   All meaningful interactive and async state lives in pure, deterministic hierarchical & orthogonal statecharts:
   ```text
   step(State, Event) -> (NextState, List<Effect>)
   ```
   - **Page-Scoped Models:** The top-level `State` is a sum type of active Views/Pages (`Services(ServicesState) | Logs(LogsState) | Settings(SettingsState)`). Switching views automatically destroys the previous view's ephemeral state — zero forgotten resets, zero cross-view leakage.
   - **Pure Derived `ViewModel`:** Never store derived UI state (`filteredRows`, `selectedCount`, `allVisibleSelected`, field visibility `'hidden' | 'locked' | 'visible'`); compute it purely from `(State, UiPrefs)`.
3. **Humble Renderer (`ui/shell/`):**
   Holds a single immutable `State` reference, swaps it on `step(State, Event)`, executes `Effect`s (network, streams, storage, routing), and projects `ViewModel` onto the surface (scoped idempotent renders or fine-grained reactive bindings on Web; SwiftUI/Compose views on Mobile; ANSI cell diffs on TUI; formatted `stdout` on CLI).
   - **Never mutate the view directly inside an event handler** — handlers *only* dispatch typed `Event`s.

---

## 3. The 4-Bucket UI State Placement Rule

Every piece of presentation state has **exactly one** legal home:

| Bucket | Examples | Legal Home | Never Put Here |
| :--- | :--- | :--- | :--- |
| **0. Derived Projections** | Filtered lists, counts, `allSelected`, field visibility (`hidden \| locked \| visible`) | **Pure selectors (`viewModel(state)`)** — never stored | Any state object |
| **1. Native Platform / Layout** | Hover, focus, breakpoints, accordions, modal Escape/backdrop, safe areas | **Host Platform / CSS / Layout Engine** | Application `State` |
| **2. Addressable Navigation** | Active page/tab, selected ID, search query, filters, sort | **`RouterPort`** (URL on Web, Deep Link on Mobile, subcommand/flags on CLI/TUI) | Ephemeral memory |
| **3. User Preferences** | Column widths, collapsed sidebar, refresh interval, theme | **Orthogonal `UiPrefs` sub-model** (versioned & clamped in `StoragePort`) | Mixed into domain/page state |
| **4. Ephemeral Interaction** | Active overlay (`None \| ConfirmModal \| Drawer`), unsaved draft, `RemoteData` | **Scoped inside the active Page/Statechart variant** (destroyed on exit) | Global flat mutable state |

---

## 4. `RemoteData`, Statecharts & Trust Boundaries

- **`RemoteData`** *(Kris Jenkins)* for every async resource:
  `NotAsked | Loading | Failure(error) | Success(data)` *(optionally `Refreshing(staleData)`)*.
- **Merge Interacting Concerns:** Keep independent sub-machines orthogonal ($A + B$), and merge interacting concerns (e.g., `autoRefresh` + `visibilitychange` / mobile resume) into **one** state machine so illegal side effects (like polling when auto-refresh is disabled) cannot be emitted.
- **Parse, Don't Validate at Every Client Edge:** Decode and normalize untrusted API/stream payloads, routes/deep-links/flags, and persisted client storage (versioned & corrupt-state resilient) before they enter `ui/core/`.
- **Surface Hygiene:** Prefer minimal/air-gapped runtimes (zero external CDNs), mandatory output escaping, non-blocking feedback (never blocking `alert`/`confirm`), and mechanically verified selector/output contracts.
