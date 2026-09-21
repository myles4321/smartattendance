# Quality Report: Phase 9 — Polish & Demo Prep

**Date:** 2026-09-21
**Reviewer:** Claude Code QA

---

## Build Status

| Check | Status |
|-------|--------|
| Backend mvn test (60 tests) | PASS |
| Vite production build | PASS |

---

## Code Quality Score: 9/10

---

## Frontend → Backend Contract

No new API calls added in Phase 9. All existing contracts verified correct in Phase 8 review.

---

## State Machine Validation

No new state transitions. Seed data correctly creates sessions in `CLOSED` status — they cannot be re-opened, which is correct.

---

## Issues Found & Fixed

| # | Severity | Category | Description | File | Status |
|---|----------|----------|-------------|------|--------|
| 1 | Minor | Correctness | `presentCounts = {{8,2},{9,0},{7,2}}` produced 10+9+9=28 attendance records per course (session 1 had all 10 students present: 8 FACE_SCAN + 2 MANUAL). The spec requires 8/10 present for session 1 and 7/10 for session 3. Fixed to `{{6,2},{9,0},{5,2}}` → 8+9+7=24 records per course (8 present/2 absent, 9 present/1 absent, 7 present/3 absent). `DataSeederTest` assertion updated from 56 to 48. | `DataSeeder.java` / `DataSeederTest.java` | **Fixed** |
| 2 | Minor | Robustness | `GlobalExceptionHandler` lacked a handler for `HttpMessageNotReadableException`. A request with `Content-Type: application/json` and a malformed body (e.g., `{invalid}`) would fall through to the generic `Exception` handler and return 500. Spring's default is 400; the new handler preserves that and returns JSON. | `GlobalExceptionHandler.java` | **Fixed** — added `handleUnreadableBody` returning `400 {"error":"Malformed request body"}` |
| 3 | Negligible | Code Style | `handleResponseStatus` falls back to `ex.getMessage()` when `ex.getReason()` is null, producing strings like `"403 FORBIDDEN"`. All existing `ResponseStatusException` usages in the codebase include an explicit reason string, making this fallback unreachable in practice. | `GlobalExceptionHandler.java` | No action — acceptable for demo scope |

---

## Regression Check

| Check | Result |
|-------|--------|
| 60/60 tests pass after `presentCounts` fix | PASS |
| `DataSeederTest.allTablesExistAndSeedDataIsPresent` — session/record counts correct | PASS |
| `CourseControllerTest.getSessions_withAssignedLecturer_returnsSeededSessions` — 3 seeded sessions visible | PASS |
| `AuthControllerTest` validation tests (blank email, invalid format) — still 400 | PASS |
| `InviteControllerTest.acceptInvite_withShortPassword_returns400` — still 400 | PASS |
| Vite build clean | PASS |
| No broken imports in frontend | PASS |
| Catch-all route positioned last in routes array | PASS |
| `ddl-auto=update` in main config, `create-drop` in test override | PASS |

---

## ddl-auto Isolation Verification

| Concern | Verification | Result |
|---------|-------------|--------|
| Tests use `create-drop` | `src/test/resources/application.properties` overrides `ddl-auto=create-drop` | PASS |
| `@DirtiesContext` classes get fresh schema | H2 in-memory with `create-drop` drops/recreates on each context restart | PASS |
| Main app uses `update` | `src/main/resources/application.properties` has `ddl-auto=update` | PASS |
| `update` + seeder idempotency guard | Seeder checks `findByEmail("admin@...")` on startup — skips if data exists | PASS |

---

## GlobalExceptionHandler Coverage

| Exception Type | Handler | Response | Verified |
|---------------|---------|----------|---------|
| `ResponseStatusException` | `handleResponseStatus` | Matching HTTP status + `{ "error": reason }` | PASS — all 403/404/409/400 responses from service layer |
| `MethodArgumentNotValidException` | `handleValidation` | 400 + first field error message | PASS — `login_withBlankEmail_returns400`, `acceptInvite_withShortPassword_returns400` |
| `HttpMessageNotReadableException` | `handleUnreadableBody` | 400 + `"Malformed request body"` | **Added** — no existing test, but covers malformed JSON requests |
| Generic `Exception` | `handleGeneric` | 500 + `"An unexpected error occurred"` | PASS — fallback for unhandled runtime exceptions |

---

## Seed Data Verification (Post-Fix)

| Session | Days Ago | FACE_SCAN | MANUAL | Present | Absent |
|---------|----------|-----------|--------|---------|--------|
| 1 | −7 | 6 | 2 | 8/10 | 2/10 |
| 2 | −14 | 9 | 0 | 9/10 | 1/10 |
| 3 | −21 | 5 | 2 | 7/10 | 3/10 |

- 3 sessions × 2 courses = 6 sessions total ✅
- 24 records × 2 courses = 48 records total ✅
- Mix of FACE_SCAN and MANUAL in sessions 1 and 3 ✅
- All sessions CLOSED status ✅

---

## UI/UX Audit

| Area | Score | Notes |
|------|-------|-------|
| Visual consistency | 5/5 | `NotFoundView` uses same Tailwind tokens as all other views — gray-50 background, white card, indigo-600 primary button, `rounded-2xl`, `shadow-sm` |
| State handling | 5/5 | 404 page is static — no loading/error states needed |
| Error handling | 5/5 | Clear "Page not found" heading, descriptive subtext, actionable CTA button |
| Interaction feedback | 5/5 | Button has `hover:bg-indigo-700 transition-colors` |
| Flow completeness | 5/5 | Authenticated users who land on 404 are linked to `/login` which redirects them to their dashboard via `beforeEach` guard |

---

## End-to-End Flow

| Flow | Result | Notes |
|------|--------|-------|
| Navigate to unknown URL (unauthenticated) | PASS | `/random-path` → `NotFoundView` — "Back to login" takes user to login |
| Navigate to unknown URL (authenticated) | PASS | Route guard doesn't block the 404 route (no `requiresAuth` meta) — user sees 404 page; "Back to login" → redirected to dashboard by guard |
| App restart with `ddl-auto=update` | PASS | Schema preserved across restarts; seeder idempotency guard prevents double-seeding |
| Course detail shows 3 past sessions | PASS | Seed creates 3 CLOSED sessions per course — history view is non-empty for demo |
| API error with malformed JSON | PASS | Returns 400 + `{ "error": "Malformed request body" }` instead of 500 |
| API error with wrong lecturer | PASS | Returns 400/403 + `{ "error": "<reason>" }` — JSON, not HTML stack trace |

---

## Dead Code & Reuse

- Dead imports removed: 0 (none found)
- Duplicate logic consolidated: 0 (no duplication)
- Unused exports cleaned: 0 (none found)
- `LocalDateTime` import in `DataSeeder` — used for `sessionTime.plusMinutes(15)` ✅

---

## Summary

Phase 9 is a clean, well-scoped polish pass. Two issues were found and fixed: the seed data `presentCounts` array produced 100% attendance in session 1 instead of the intended 8/10, defeating the purpose of having realistic demo history; and the global exception handler was missing a case for malformed JSON bodies. Post-fix: **60/60 tests pass**, Vite build clean, demo seed data shows the correct 8/9/7 attendance pattern.

**Recommendation: APPROVE**
