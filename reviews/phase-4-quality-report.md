# Quality Report: Phase 4 — Course & Student Views

**Date:** 2026-09-14
**Reviewer:** Claude Code QA

---

## Build Status

| Check | Status |
|-------|--------|
| Backend `mvn test` | PASS — 31/31 |
| Backend compile | PASS |
| Frontend (Vue/Vite) | PASS — no errors |

---

## Code Quality Score: 8.0/10

---

## Frontend → Backend Contract

| API Call | Endpoint Exists | Payload Shape Matches | Response Shape Matches | Status |
|----------|----------------|-----------------------|------------------------|--------|
| `GET /lecturer/courses/${courseId}/students` | YES | YES — path param `Long` | YES — `StudentSummary[]` with all fields | PASS |
| `GET /lecturer/courses/${courseId}/sessions` | YES | YES — path param `Long` | YES — `SessionSummary[]` with all fields | PASS |
| `GET /lecturer/courses` (fallback in CourseDetailView) | YES | N/A (GET) | YES — `CourseSummary[]` with `id`, `name`, `courseCode` | PASS |

---

## State Machine Validation

| Entity | Guard | Behavior | Status |
|--------|-------|----------|--------|
| Course ownership | `findByLecturerIdAndCourseId` — returns 403 if not assigned | Correct — both endpoints protected | PASS |
| No-token access | Spring Security `anyRequest().authenticated()` | Correct — 401 returned | PASS |
| Admin accessing lecturer endpoint | `hasAuthority("LECTURER")` in SecurityConfig (after fix) | Correct — 403 at filter layer | PASS |

---

## Security Audit

| Check | Result |
|-------|--------|
| `/api/lecturer/**` requires LECTURER authority | PASS — fixed, added to SecurityConfig |
| `/api/admin/**` requires ADMIN authority | PASS — unchanged |
| Lecturer accessing another lecturer's course | PASS — 403 from `verifyLecturerOwnsCourse` |
| Unauthenticated access to lecturer endpoints | PASS — 401 |
| Admin JWT accessing `/api/lecturer/**` | PASS — 403 at filter layer (after fix) |
| `@AuthenticationPrincipal` null safety | PASS — `JwtAuthFilter` always sets principal or sends 401 before controller is reached |

---

## Issues Found & Fixed

| # | Severity | Category | Description | File | Status |
|---|----------|----------|-------------|------|--------|
| 1 | **HIGH** | Performance | N+1 queries in `getCourseStudents` — `existsByStudentId` called per student (1+N queries for N students) | `LecturerController.java`, `FaceProfileRepository.java` | **FIXED** — batch query `findStudentIdsWithProfileIn` returns `Set<Long>` in one query |
| 2 | **HIGH** | Performance | N+1 queries in `getCourseSessions` — `countBySessionId` called per session (2+M queries for M sessions) | `LecturerController.java`, `AttendanceRecordRepository.java` | **FIXED** — batch GROUP BY query `countBySessionIdIn` returns all counts in one query |
| 3 | **MODERATE** | Security | `/api/lecturer/**` not role-gated at Spring Security filter layer — relied entirely on application-level ownership check; any valid JWT (including ADMIN) passed through | `SecurityConfig.java` | **FIXED** — added `.requestMatchers("/api/lecturer/**").hasAuthority("LECTURER")` |
| 4 | **MODERATE** | UX | Direct URL navigation to `/lecturer/courses/:courseId` (bookmarked URL, refresh) showed "Course" header with no course code — `courseName`/`courseCode` only passed as query params from dashboard | `CourseDetailView.vue` | **FIXED** — made refs reactive; added `fetchCourseInfo()` that calls `GET /lecturer/courses` and filters by id when params are absent |
| 5 | **MODERATE** | UX | Disabled "Start New Session" button used `title` attribute for tooltip — invisible in Chrome/Edge (browser suppresses tooltips on disabled elements) | `CourseDetailView.vue` | **FIXED** — added visible `<span class="start-session-hint">Available in the next update</span>` below button |
| 6 | **MINOR** | Testing | `hasFaceProfile` test assertion used `.isBoolean()` instead of `.value(true)` — all seeded students have face profile rows so the value is always predictable | `CourseControllerTest.java` | **FIXED** — changed to `.value(true)` with explanatory comment |

---

## Regression Check

| Check | Result |
|-------|--------|
| `POST /api/auth/login` still works | PASS — AuthController unchanged |
| `GET /api/admin/dashboard` still works | PASS — AdminController unchanged |
| `GET /api/lecturer/courses` still works | PASS — endpoint in LecturerController unchanged |
| InviteControllerTest (13 tests) | PASS — no regressions |
| AuthControllerTest (10 tests) | PASS — no regressions |
| DataSeederTest (2 tests) | PASS — no regressions |
| Existing frontend routes unchanged | PASS — only added 2 new protected routes |
| SecurityConfig ADMIN rule unchanged | PASS — new LECTURER rule inserted before `anyRequest()` |

---

## Performance After Fix

| Endpoint | Queries Before | Queries After |
|----------|---------------|---------------|
| `GET /lecturer/courses/{courseId}/students` (N students) | 1 + N | 2 (fixed) |
| `GET /lecturer/courses/{courseId}/sessions` (M sessions) | 2 + M | 3 (fixed) |

---

## UI/UX Audit

| Area | Score | Notes |
|------|-------|-------|
| Visual consistency | 5/5 | Purple gradient header, same card style, tab pattern, badge colours all match Phase 3 |
| State handling | 5/5 | Loading skeleton, error with retry, empty state on both tabs; both tabs load in parallel on mount |
| Error handling | 4/5 | Good — all network errors surfaced with retry; minor: course header shows "Course" during slow network before `fetchCourseInfo` resolves (acceptable) |
| Interaction feedback | 5/5 | Disabled button clearly marked with opacity + "Available in the next update" hint (after fix) |
| Flow completeness | 5/5 | Dashboard → course card → students tab; tab switch to sessions; empty state with disabled button; direct URL also handled (after fix) |

---

## End-to-End Flow Results

| Flow | Persona | Result | Notes |
|------|---------|--------|-------|
| Click course card → Course detail page | Lecturer | PASS | route-link passes name+code as query params; page shows correct header |
| Direct URL / bookmark / refresh | Lecturer | PASS (after fix) | `fetchCourseInfo` fetches name+code from `/lecturer/courses` if params absent |
| Students tab loads with face profile badges | Lecturer | PASS | All 10 seeded students show green "Enrolled" badge |
| Sessions tab shows empty state | Lecturer | PASS | "No sessions yet" message + disabled button with hint |
| Cross-course access (James → Sarah's course) | Lecturer | PASS | 403 at ownership check |
| Unauthenticated direct URL | — | PASS | Redirected to `/login` by router guard |
| Admin accessing `/lecturer/courses/1/students` | Admin | PASS (after fix) | 403 at Spring Security filter layer |

---

## Dead Code & Reuse

- Unused imports removed: 0 (none found)
- Dead variables: 0 (all `router`, `authStore` references verified as used)
- CSS duplication: Acknowledged — Vue `<style scoped>` intentionally isolates per-component; no shared stylesheet needed at this scale
- `CourseSummary` DTO correctly shared between AdminController and LecturerController

---

## Summary

Phase 4 is well-structured with clean ownership-based authorization and consistent UI patterns. Two significant N+1 query bugs were found and fixed (batch face profile lookup + batch session count), and the security filter was tightened to enforce the LECTURER role at the framework layer rather than relying solely on the application-level ownership check. A UX regression for bookmarked/direct URLs was also fixed. After all fixes, 31/31 tests pass and the Vite build is clean.

**Recommendation: APPROVE** (all 6 issues resolved in this session)
