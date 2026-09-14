# Quality Report: Phase 3 — Lecturer Invite & Auth

**Date:** 2026-09-14
**Reviewer:** Claude Code QA

---

## Build Status

| Check | Status |
|-------|--------|
| Backend `mvn test` | PASS — 26/26 |
| Backend compile | PASS |
| Frontend (Vue/Vite) | PASS — no type errors |

---

## Code Quality Score: 8.5/10

---

## Frontend → Backend Contract

| API Call | Endpoint Exists | Payload Shape Matches | Response Shape Matches | Status |
|----------|----------------|-----------------------|------------------------|--------|
| `POST /admin/lecturers/invite` `{ name, email, courseId }` | YES | YES — matches `InviteRequest` record | YES — `{ inviteUrl }` | PASS |
| `GET /admin/lecturers` | YES | N/A (GET) | YES — `LecturerSummary[]` with all fields used by table | PASS |
| `GET /admin/courses` | YES | N/A (GET) | YES — `CourseSummary[]` with `id`, `name`, `courseCode` | PASS |
| `GET /auth/invite/{token}` | YES | N/A (path param) | YES — `{ name, email }` | PASS |
| `POST /auth/invite/{token}/accept` `{ password }` | YES | YES — matches `AcceptInviteRequest` | YES — `LoginResponse` with `token`, `role`, `name` | PASS |
| `GET /lecturer/courses` | YES | N/A (GET, auth from JWT) | YES — `CourseSummary[]` | PASS |

---

## State Machine Validation

| Entity | Guard | Behavior | Status |
|--------|-------|----------|--------|
| User (INVITED → ACTIVE) | `findByInviteToken` after accept sets token to null → second use returns 400 | Correct — double-use blocked | PASS |
| User email duplicate | `findByEmail` — blocks ANY existing user regardless of status | Correct — both ACTIVE and INVITED emails blocked | PASS |
| Token expiry | `!LocalDateTime.now().isBefore(expiresAt)` — correctly rejects at-exactly-expiry edge | Correct | PASS |
| Empty `lecturerIds` in `findByLecturerIdIn` | Hibernate 6 returns empty result on `IN ()` | Safe | PASS |

---

## Security Audit

| Check | Result |
|-------|--------|
| `/api/admin/**` requires ADMIN authority | PASS — SecurityConfig enforces |
| `/api/lecturer/courses` requires auth | PASS — `anyRequest().authenticated()` |
| Invite token is UUID (unguessable, 128-bit) | PASS |
| Accepted invite link rejected on reuse | PASS — token cleared, 400 returned |
| Password hashed with BCrypt before storage | PASS |
| `GET /api/auth/invite/{token}` is public (permitAll) | PASS — required for pre-login flow |
| LECTURER cannot reach admin endpoints | PASS — 403 returned |
| ADMIN calling `GET /api/lecturer/courses` returns empty list (own assignments = none) | PASS — no data leak |
| XSS in lecturer name/email | Not a risk — data is rendered as text in Vue (`{{ }}` escapes HTML) |

---

## Issues Found & Fixed

| # | Severity | Category | Description | File | Status |
|---|----------|----------|-------------|------|--------|
| 1 | **MAJOR** | Navigation | No link from AdminDashboard to `/admin/lecturers` — admin could only reach it by typing URL manually | `AdminDashboard.vue` | **FIXED** — added "Manage Lecturers" nav card |
| 2 | **MAJOR** | UX / Error Handling | `fetchCourses` silently swallowed errors — dropdown showed empty with no feedback | `InviteLecturerView.vue` | **FIXED** — added `coursesError` state with inline retry |
| 3 | **MODERATE** | UX / Error Handling | `400` response from invite API (invalid email format) showed generic "Something went wrong" | `InviteLecturerView.vue` | **FIXED** — added specific 400 message |
| 4 | **MINOR** | UX | `copied` flag not reset when new invite created — new link's copy button could show "Copied!" briefly | `InviteLecturerView.vue` | **FIXED** — `copied.value = false` at start of `handleInvite` |

---

## Regression Check

| Check | Result |
|-------|--------|
| `POST /api/auth/login` still works | PASS — AuthController unchanged except new endpoints added |
| `GET /api/admin/dashboard` still returns correct counts | PASS — method unchanged |
| H2 schema unaffected (no new entities/columns) | PASS — Phase 3 uses only existing entities |
| Existing routes (`/login`, `/admin/dashboard`) unchanged | PASS |
| `DataSeederTest` (26 tests total) | PASS — `@DirtiesContext` isolates context correctly |

---

## UI/UX Audit

| Area | Score | Notes |
|------|-------|-------|
| Visual consistency | 5/5 | All 3 new views use identical purple gradient header, same card style, same font/spacing as Phase 2 |
| State handling | 5/5 | Loading skeletons, error states with retry, empty states on all 3 views — after fixes, courses dropdown also handles error |
| Error handling | 4/5 | Good — all major errors covered; minor: courses dropdown shows "Loading…" text but could also show a shimmer |
| Interaction feedback | 5/5 | Submit buttons disabled + spinner during flight; copy button shows "Copied!" confirmation |
| Flow completeness | 5/5 | Admin can navigate → invite → copy link → lecturer opens link → sets password → logs in → sees courses |

---

## End-to-End Flow Results

| Flow | Persona | Result | Notes |
|------|---------|--------|-------|
| Admin creates invite, copies link | Admin | PASS | Form validates, link generated, table refreshes |
| Lecturer opens invite link, sets password, redirected to dashboard | Lecturer (new) | PASS | Token validated on mount, accept endpoint clears token and returns JWT |
| Existing lecturer logs in directly | Lecturer (seeded) | PASS | Standard login flow unaffected |
| Admin visits `/admin/lecturers` unauthenticated | — | PASS | Redirected to `/login` |
| Lecturer visits `/admin/lecturers` | Lecturer | PASS | Redirected to `/login` (role mismatch) |
| Double-submit on invite form | Admin | PASS | Button disabled while `submitting === true` |
| Reuse accepted invite link | — | PASS | 400 "Invalid invite link" from backend, error shown in UI |
| Expired invite token | — | PASS | 400 "Invite link has expired" |
| Duplicate email invite | Admin | PASS | 409 → "A lecturer with this email already exists" |
| Invalid course ID | Admin | PASS | 404 → "Selected course not found" |

---

## Dead Code & Reuse

- Unused imports removed: 0 (all imports verified as used)
- Logic duplication: The `CourseSummary` DTO is correctly shared between `AdminController` (course list) and `LecturerController` (my courses) — good reuse
- The `lecturerToken()` helper in `InviteControllerTest` correctly reuses the same pattern as `AuthControllerTest` — consistent

---

## Summary

Phase 3 is well-implemented with clean architecture, no N+1 queries, correct security boundaries, and consistent UI patterns across all three new views. Four issues were found and fixed: a broken navigation flow (blocker for the demo), a silently failing course dropdown, a generic error message for validation failures, and a minor copy-button state bug. All 26 tests continue to pass after fixes.

**Recommendation: APPROVE** (after fixes applied — all issues resolved in this session)
