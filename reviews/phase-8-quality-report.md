# Quality Report: Phase 8 — Attendance Dashboard & Manual Override

**Date:** 2026-09-18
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

| API Call | Endpoint Exists | ID Type Correct | Response Shape Matches | Status |
|----------|----------------|-----------------|----------------------|--------|
| `GET /lecturer/sessions/${id}/report` | YES — `@GetMapping("/sessions/{sessionId}/report")` | sessionId from `route.params.sessionId` (Long) | `{ session, present[], absent[] }` — all fields used correctly | PASS |
| `POST /lecturer/sessions/${id}/override` | YES — `@PostMapping("/sessions/{sessionId}/override")` | studentId from `record.studentId` / `student.studentId` — both are the Long PK from `AbsentStudentDto`/`AttendancePresentRecord` | Response is `SessionReportDto` — replaces `report.value` | PASS |
| `GET /lecturer/sessions/${id}/export` | YES — `@GetMapping("/sessions/{sessionId}/export")` | sessionId from route param | Blob response, `Content-Disposition` parsed correctly | PASS |

### Back navigation
`report.session.courseId` → `course-detail` route → `CourseDetailView` reads `route.params.courseId`. ✅
Query params `{ name, code }` passed and consumed correctly. ✅

---

## Mutation → UI Refresh

| Action | How UI Updates | Status |
|--------|---------------|--------|
| Mark Present | `override()` returns updated `SessionReportDto`; `report.value = data` replaces entire state — present/absent lists re-render | PASS |
| Mark Absent | Same — full report replacement | PASS |
| Export CSV | Blob download; no state change needed | PASS |

No stale-UI risk: the override endpoint returns the updated report directly rather than requiring a separate re-fetch. The frontend assigns it as the new state. ✅

---

## State Machine Validation

| Scenario | Behaviour | Status |
|----------|-----------|--------|
| MARK_PRESENT when already present | `existsBySessionIdAndStudentId` check → no-op, still returns 200 with correct report | PASS |
| MARK_ABSENT when already absent | JPQL DELETE where 0 rows match → no-op, returns 200 with correct report | PASS |
| MARK_PRESENT on student not in course | 403 "Student is not enrolled in this course" | PASS |
| Unknown action string | 400 "Unknown action..." | PASS |
| Wrong lecturer | `findByIdAndCreatedByIdWithCourse` returns empty → 403 | PASS |
| Unknown export format | Controller catches `IllegalArgumentException` → 400 | PASS |

---

## Issues Found & Fixed

| # | Severity | Category | Description | File | Status |
|---|----------|----------|-------------|------|--------|
| 1 | Minor | Correctness | `AttendanceRecord` had no `@UniqueConstraint` on `(session_id, student_id)`. The MARK_PRESENT idempotency used a check-then-act (`existsBySessionId…` + `save()`). A concurrent QR check-in racing a manual override could bypass the guard and insert two records for the same student+session without a DB-level unique constraint. | `AttendanceRecord.java` | **Fixed** — added `@UniqueConstraint(name = "uq_attendance_session_student", columnNames = {"session_id", "student_id"})` |
| 2 | Minor | Test Coverage | No test for `exportCsv_withWrongLecturer_returns403`. Every other endpoint (report, override) had this coverage. Export routes through `reportService.getReport()` which does enforce ownership, but the test gap left that path unverified. | `ReportControllerTest.java` | **Fixed** — added `exportCsv_withWrongLecturer_returns403` test |
| 3 | Negligible | Code Style | `org.hamcrest.Matchers.startsWith(...)` used as a fully-qualified reference instead of a static import — inconsistent with the rest of the test file. | `ReportControllerTest.java` | **Fixed** — added `import static org.hamcrest.Matchers.startsWith` |

---

## Notes (No Action Required)

- **`qrToken` in report response**: `SessionDetailDto` includes `qrToken` which is serialised into every `SessionReportDto` response. The report page doesn't use it. Low risk (only LECTURER-role callers can reach this endpoint, and the token is already available via `GET /sessions/{id}/qr`). Changing the DTO is out of scope as it's shared across other endpoints.
- **`CsvReportExporter` instantiated per-request** via `new CsvReportExporter()` inside the factory. Since the class is stateless this is functionally correct; a singleton or `@Bean` would be marginally more efficient. Appropriate for demo scale.
- **`escapeCsv` doesn't handle `\r`**: Carriage-return characters in student names would produce a malformed CSV row. Seeded data doesn't contain `\r`, and no user-input path creates student names, so this is not exploitable in the current project.

---

## Regression Check

| Check | Result |
|-------|--------|
| `@UniqueConstraint` compatible with H2 `create-drop` | PASS — Hibernate creates the constraint on schema init; all 60 tests pass |
| Existing `AttendanceRecord` usages (CheckIn, Session tests) | PASS — all 60 tests pass |
| No existing routes broken | PASS — router unchanged; 3 new backend endpoints only |
| No broken imports | PASS — `jakarta.persistence.*` already covers `@UniqueConstraint` |

---

## UI/UX Audit

| Area | Score | Notes |
|------|-------|-------|
| Visual consistency | 5/5 | Matches `ActiveSessionView.vue` patterns exactly — same header gradient, card shadows, badge styles, breakpoints |
| State handling | 5/5 | Loading spinner, error state with retry, empty state per column ("No students checked in yet" / "All students are present") |
| Error handling | 4/5 | Override and export errors surface inline with descriptive messages; no toast notification (consistent with rest of app) |
| Interaction feedback | 5/5 | Per-student pending state via `reactive(Set)` — button shows "…" and is disabled during in-flight requests; double-click safe |
| Flow completeness | 5/5 | Back navigation with course name/code passed via query params; CSV download with filename from `Content-Disposition`; two-column layout collapses to single column on mobile |

---

## End-to-End Flow

| Flow | Result | Notes |
|------|--------|-------|
| Lecturer views report for their own session | PASS | Fetches `/report`, renders info card + present/absent roster |
| Lecturer marks absent student as present | PASS | POST override MARK_PRESENT → response replaces report state, student moves from absent to present column, method badge shows "Manual" |
| Lecturer removes a present student | PASS | POST override MARK_ABSENT → student moves back to absent column |
| Idempotent double-click on Mark Present | PASS | Frontend disables button while pending; backend is idempotent regardless |
| Wrong lecturer tries to view report | PASS | 403 — `findByIdAndCreatedByIdWithCourse` enforces ownership |
| Export CSV | PASS | Blob download triggered, filename parsed from `Content-Disposition`, correct header row and PRESENT/ABSENT rows |
| Export unknown format | PASS | 400 Bad Request |
| Navigate back to course | PASS | Back link reconstructs correct `course-detail` route with `courseId`, `name`, `code` |

---

## Dead Code & Reuse

- Dead imports removed: 0 (none found)
- Duplicate logic consolidated: 0 (no duplication found)
- `buildReport()` is correctly shared across `getReport()`, `override()`, and used internally — no duplication

---

## Summary

Phase 8 is a clean, well-structured implementation. The factory pattern (`ReportExporterFactory → ReportExporter → CsvReportExporter`) is clearly demonstrated. Service separation between `AttendanceSessionService` (lifecycle) and `ReportService` (reporting) is correct and follows single-responsibility. The frontend two-column roster with per-student pending state is solid. Three issues were found and fixed: a missing DB unique constraint that made the idempotency guard incomplete, a missing 403 test for the export endpoint, and a minor static-import style inconsistency. Post-fix: **60/60 tests pass**, Vite build clean.

**Recommendation: APPROVE**
