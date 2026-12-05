# 02 — Frontend: MVU, Explicit UI State & URL Addressability

Frontends inherit the exact same four DMMF/FCIS pillars from [01 — Architecture](01-architecture-dmmf-fcis.md), projected onto interactive user interfaces. Concrete language/runtime choices (e.g., Zero-NPM Pure Vanilla ES6) live under `stacks/`.

---

## 1. Single Domain Authority (Thin Driving Adapter vs. Client Core)

Choose one clear authority model per application:

- **Backend-Backed UI (Default when a backend exists):**
  - The frontend is strictly a **Driving Adapter**. **Never** duplicate backend domain rules, validation logic, or state transitions on the client.
  - The backend projects ready-to-render domain and visibility state over JSON / streaming events; the UI owns *only* ephemeral presentation state (active tab, open modal, filter query, unsaved draft, async fetch status) and maps user actions 1:1 to backend commands.
- **Local-First / Client-Only UI (e.g., offline apps, interactive engines, standalone editors):**
  - The client owns a pure **Functional Core** (`core/` or `engine/`) completely decoupled from UI globals, DOM, network, storage, and ambient clocks via narrow ports (`ClockPort`, `StoragePort`).

---

## 2. Unidirectional Data Flow / MVU (*The Elm Architecture*)

Never use the view tree / DOM as a database (no reading state back out of CSS classes, attributes, or scattered globals). Structure interactive UI state as **Model–View–Update**:

- **Model:** One immutable state structure (or per-workspace state) as the single source of truth.
- **Update *(Pure Functional Core)*:** `(model, msg) -> (nextModel, effects)` — testable in-memory with zero UI runtime, zero network, and zero timers.
- **View *(Pure Projection)*:** Deterministic render/patch derived strictly from `model` (including engine-projected visibility states such as `hidden | locked | visible`).
- **Runtime *(Imperative Shell)*:** Executes network requests, streams (SSE/WebSocket), persistence, timers, and UI event handling, dispatching outcomes back as messages.

---

## 3. State-Space Reduction: `RemoteData`, Statecharts & Zero Shadow State

Eliminate boolean-flag soup (`{ isLoading: true, error: "...", data: [...] }`) and client/server state drift:

- **`RemoteData`** *(Kris Jenkins)* for every async resource:
  `NotAsked | Loading | Failure(error) | Success(data)` *(optionally `Refreshing(staleData)` for stale-while-revalidate)*.
- **Hierarchical & Orthogonal UI Statecharts (*Harel*):**
  - Scope ephemeral UI state strictly inside its parent state variant (e.g., `Modal.Closed | Modal.ConfirmBulk(targets)` — closing the modal destroys its payload by construction).
  - Keep independent UI concerns (e.g., filter bar, active drawer) in separate orthogonal sub-machines ($A + B$), and merge interacting concerns (e.g., `autoRefresh` + `visibilitychange` tab resume) into **one** pure state machine so illegal side effects (like polling while auto-refresh is off) cannot be emitted.
- **Minimal Essential State Only:** Never store derived UI state (`filteredRows`, `selectedCount`, `allVisibleSelected`); compute it purely in `view(model)` selectors.
- **Authoritative Lifecycle State (Zero Client Shadow Guessing):** Every async/background backend operation must expose its full lifecycle (`QUEUED | RUNNING | SUCCEEDED | FAILED | CANCELLED`) from the server so the UI renders authoritative state directly instead of faking spinners with fragile client-side timers.
- **Parse, Don't Validate at Client Trust Boundaries:** Decode and normalize all three untrusted client inputs at the shell edge before they enter `model`:
  1. API / stream payloads
  2. URL route / query / hash parameters
  3. Local persisted state (`localStorage` / IndexedDB — always versioned and resilient to stale or corrupt schemas).

---

## 4. URL-Addressable UI State (Deep-Linking)

- **Rule:** Navigation, active tab/view, selected entity, filters, search queries, and shareable workbench state **must live in the URL**, never trapped in ephemeral in-memory state.
- Model routing as a narrow **Port** (`RouterPort`: `parseUrl -> Route`, `syncUrl(model)`). Reloading the page, using Back/Forward, or sharing a link must reconstruct the exact same UI state.

---

## 5. UI Shell & Runtime Hygiene

- **Minimal Runtime / Air-Gapped Bias:** Prefer minimal or zero-dependency client runtimes with zero external CDN links, verified statically in the dev loop (see `stacks/`).
- **Event Efficiency:** Prefer container-level event delegation over binding per-row closures inside render loops.
- **Mandatory Output Escaping:** Render untrusted strings as plain text by default; escape all dynamic strings whenever constructing markup.
- **Non-Blocking Feedback:** Never use blocking modal browser dialogs (`alert`, `confirm`); use non-blocking toasts, inline status feedback, and accessible modal dialogs.
- **Stable Selector Contracts:** Maintain explicit, stable UI selector contracts verified mechanically against markup and E2E tests.
