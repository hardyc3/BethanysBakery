# A3 Phase Issues — Running List

Source: spec-compliance phase-gate agent (session ses_dc1769897ffe9gV59gFRwgLI5e), original RESULT: FAIL.
Security gate (FAIL) also reported blocker B1 + warnings W1/W2. All fixed below.

## Blockers (were failing the gate)

### B1 — Recipient preview panel never showed masked recipients (`getParcelableExtra` on Serializable)
- **Fix:** `RecipientPreviewActivity` → `getSerializableExtra("preview")`. **DONE**.
- **Status:** FIXED.

### B2 — Overview never loaded the published menu (card never rendered)
- **Fix:** `OverviewFragment` loads menus via `MenusViewModel`, picks PUBLISHED (fallback most recent), renders week/Live badge/bake days/Edit+Share. `getPublicConfig` added to `AdminApi` + `MenuRepository`; `PublicConfig`/`PublicNotificationOptions`/`NotificationEventOption` models added. **DONE**.
- **Status:** FIXED.

### B3 (security) — Destructive cancel without confirmation/reason (`removeBakingDay` called `cancelMenuDate(null reason)`)
- **Fix:** Removed dead `removeBakingDay()` and `updateOffering()` methods (no callers) from `MenuEditorViewModel`; removed now-dead `findDate()` helper. Date cancel only via `confirmCancelDate()`/`cancelSelectedDate(reason)` with confirmation + reason. **DONE**.
- **Status:** FIXED.

### W1 (security) — Client did not enforce non-empty cancel reason
- **Fix:** `confirmCancelMenu`/`confirmCancelDate` now show "A reason is required to cancel." and block submission when blank. `cancel_reason_hint` → "Reason required". **DONE**.
- **Status:** FIXED.

### W2 (security) — `updateOffering` was a local-only optimistic mutation (dead code)
- **Fix:** Removed with B3 (no callers; item authoring owned by A4/A5). **DONE**.
- **Status:** FIXED.

## Gaps

### G1 — "Orders close" cutoff captured but discarded
- **Fix:** `ordersClose` is read-only (not an editable input), displays the server's `orderCutoffAt` from the pickup window (server-derived per domain model §6). `deriveWindows` already ignores client-sent cutoff. **DONE**.
- **Status:** FIXED.

### G3 — Hardcoded config values that should come from server config
- **Fix:** `getPublicConfig` added; editor fetches and sets pickup address from server. Public menu URL keeps string default as fallback (handoff note: share-link depends on public web route availability). **DONE**.
- **Status:** FIXED.

### G4 — Date-level cancel wired to editor UI
- **Fix:** "Cancel this baking day" button + `confirmCancelDate()` → `cancelSelectedDate(reason)`. **DONE**.
- **Status:** FIXED.

### G5 — Minor
- `Offering.customizationGroups` typed `List<Object>` (matches openapi generically). **DONE**.
- `dayLabel()` returns selected day full label or `this_day` string. **DONE**.
- Dead `recipientPreview()` helper removed. **DONE**.
- **Status:** FIXED.

## Test plan (still open — gates pending re-run)
- Executed unit tests: `MenuDateUtilsTest` (5), `OfferingAvailabilityTest` (4), `MenuEditorViewModelTest` (6) — all green.
- Instrumented tests added: `MenuEditorViewModelInstrumentedTest`, `MenusViewModelInstrumentedTest` (compile OK; run on device).
- **Still missing:** MockWebServer coverage for `getMenu`, `updateMenu`, `deleteDraftMenu`, `getMenuDate`, `updateMenuDate`, `deleteDraftMenuDate`, `cancelMenuDate`, pickup windows, offerings; instrumented Activity/Fragment UI tests (overview, editor navigation, day switching, publish/cancel dialogs, recipient chip, preview panel); accessibility tests.
- **Status:** IN PROGRESS.
