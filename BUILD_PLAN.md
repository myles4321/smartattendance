# SmartAttendance — Build Plan (9 Phases)

**Rule:** Complete each phase fully before starting the next. Each phase has something you can demo.

---

## Phase 0 — Project Scaffolding
**Deliverable:** Both apps run locally, talk to each other, AND a face recognition spike confirms your model setup works.

### Face Recognition Spike (do this first — 1 hour)
Before writing a single Spring Boot class, validate that JavaCV + OpenCV works on your machine:
1. Create a standalone Java `main()` class (outside the Spring project)
2. Load a pretrained face model file
3. Run detection on a test image and print the result
4. If this fails, fix it now — not after 6 phases of backend are built around it

### Backend (Spring Boot)
1. Go to https://start.spring.io, generate a project with:
   - Java 17, Maven, Spring Boot 3.x
   - Dependencies: Spring Web, Spring Data JPA, Spring Security, H2 Database, Lombok, Validation
2. Add these manually to `pom.xml` after generation:
   ```xml
   <!-- JWT -->
   <dependency>
     <groupId>io.jsonwebtoken</groupId>
     <artifactId>jjwt-api</artifactId>
     <version>0.11.5</version>
   </dependency>
   <dependency>
     <groupId>io.jsonwebtoken</groupId>
     <artifactId>jjwt-impl</artifactId>
     <version>0.11.5</version>
     <scope>runtime</scope>
   </dependency>
   <dependency>
     <groupId>io.jsonwebtoken</groupId>
     <artifactId>jjwt-jackson</artifactId>
     <version>0.11.5</version>
     <scope>runtime</scope>
   </dependency>

   <!-- QR Code -->
   <dependency>
     <groupId>com.google.zxing</groupId>
     <artifactId>core</artifactId>
     <version>3.5.2</version>
   </dependency>
   <dependency>
     <groupId>com.google.zxing</groupId>
     <artifactId>javase</artifactId>
     <version>3.5.2</version>
   </dependency>

   <!-- Face Recognition — use OS-specific classifier, NOT javacv-platform (that's ~1.5GB) -->
   <dependency>
     <groupId>org.bytedeco</groupId>
     <artifactId>javacv</artifactId>
     <version>1.5.9</version>
   </dependency>
   <dependency>
     <groupId>org.bytedeco</groupId>
     <artifactId>opencv-platform</artifactId>
     <version>4.7.0-1.5.9</version>
   </dependency>
   ```
3. Configure `application.properties`:
   ```properties
   # Database
   spring.datasource.url=jdbc:h2:mem:smartattendance
   spring.datasource.driver-class-name=org.h2.Driver
   spring.h2.console.enabled=true
   spring.jpa.hibernate.ddl-auto=create-drop

   # JWT — use env variable with a dev fallback, never hardcode a real secret
   jwt.secret=${JWT_SECRET:dev-only-secret-change-before-any-real-use}
   jwt.expiry-hours=24

   # CORS
   cors.allowed-origin=http://localhost:5173

   # File upload limits (prevents large image abuse on check-in endpoint)
   spring.servlet.multipart.max-file-size=5MB
   spring.servlet.multipart.max-request-size=5MB

   # Face recognition — configurable path and threshold so you can tune without recompiling
   face.model.path=./models/
   face.similarity.threshold=0.6

   # Check-in base URL — swap this for ngrok URL during demo
   checkin.base-url=http://localhost:5173
   ```
4. Face model files: download your pretrained model (see Phase 6) and place it in a `models/` folder at the project root. Add `models/` to `.gitignore` — do NOT commit model files, they are 50–200MB each.
5. Create: `GET /api/health` → `{ "status": "ok" }`
6. Run the app, confirm H2 console loads at `localhost:8080/h2-console`

### Frontend (Vue.js)
1. Run: `npm create vue@latest smart-attendance-ui`
   - Select: Vue Router, Pinia (state management)
2. Add: `npm install axios`
3. Create a placeholder `App.vue` that calls `GET /api/health` on load and shows the response
4. Run `npm run dev`, confirm it loads at `localhost:5173` and shows "ok"

### HTTPS for Demo — Plan This Now
The student check-in page requires camera access, which requires HTTPS on mobile browsers. Plan your demo setup here, not in Phase 9:
- **Option A (recommended):** Install ngrok. Before any demo or phone test, run `ngrok http 5173` and update `checkin.base-url` in `application.properties` to the ngrok URL.
- **Option B:** Run Vue dev server with HTTPS: `vite --https` (requires a self-signed cert)

**Done when:** Backend runs, frontend shows "ok" from backend, and the face recognition spike loads a model and processes a test image without crashing.

---

## Phase 1 — Data Models & Database Schema
**Deliverable:** H2 database has all tables with seeded data.

Create these Java entity classes (in `com.smartattendance.model`). Each maps to one DB table:

| Entity | Key Fields |
|---|---|
| `User` | id, name, email, passwordHash, role (ADMIN/LECTURER), status (INVITED/ACTIVE), **inviteToken (String, nullable), inviteExpiresAt (LocalDateTime, nullable)**, createdAt |
| `Course` | id, name, courseCode |
| `LecturerCourseAssignment` | id, lecturer (ManyToOne → User), course (ManyToOne → Course) |
| `Student` | id, name, studentId, email, course (ManyToOne → Course) |
| `FaceProfile` | id, student (OneToOne → Student), embeddingJson (String), referenceImagePath (String) |
| `AttendanceSession` | id, course (ManyToOne → Course), **createdBy (ManyToOne → User)**, classDate (LocalDate), qrToken (String, unique), createdAt, expiresAt, status (OPEN/CLOSED) |
| `AttendanceRecord` | id, session (ManyToOne → AttendanceSession), student (ManyToOne → Student), checkInTime (LocalDateTime), method (FACE_SCAN/MANUAL) |

> Note: `inviteToken`/`inviteExpiresAt` are on `User` now so the entity is complete from the start.
> `createdBy` on `AttendanceSession` records which lecturer ran the session — needed for security checks and admin audit.

Create one `JpaRepository` interface per entity (Repository pattern — keeps DB logic out of business code):

```java
UserRepository          → findByEmail, findByInviteToken, findByStatus
CourseRepository        → (standard JpaRepository methods sufficient)
LecturerCourseAssignmentRepository → findByLecturerId
StudentRepository       → findByCourseId
FaceProfileRepository   → findByStudentId
AttendanceSessionRepository → findByQrToken, findByCourseIdAndClassDate
AttendanceRecordRepository  → findBySessionId, existsBySessionIdAndStudentId
```

### Seed Data
Create `DataSeeder.java` with `@Component` + `CommandLineRunner`. Seed on startup:
- 1 Admin account (bcrypt-hashed password)
- 2 Courses (e.g., "Software Engineering", "Data Structures")
- 2 Lecturers (status: ACTIVE, already assigned to courses)
- 10 Students per course (realistic names, studentId like "B00123456", email)
- `FaceProfile` records with `referenceImagePath` pointing to files in `models/faces/{studentId}.jpg`

> Reference photos are required for Phase 6 to work. Source them before you get there:
> - Take photos of classmates/yourself, or
> - Use a public dataset like LFW (Labeled Faces in the Wild) for demo purposes
> Place photos in `models/faces/` (already gitignored with the model files)

**Done when:** H2 console at `localhost:8080/h2-console` shows all tables with seeded rows.

---

## Phase 2 — Admin Authentication
**Deliverable:** Admin logs in, gets a JWT, sees a protected dashboard. Logout works.

**Backend:**
- `JwtService.java` — generates + validates tokens with userId/email/role claims; reads secret from `${jwt.secret}`
- `JwtAuthFilter.java` — reads `Authorization: Bearer` header, sets Spring Security context
- `SecurityConfig.java`:
  - Permit: `POST /api/auth/**`, `GET /api/health`, `GET /api/checkin/**`, `POST /api/checkin/**`
  - Authenticate: everything else
  - Disable CSRF (REST API, no sessions)
  - Add `JwtAuthFilter` before `UsernamePasswordAuthenticationFilter`
- `POST /api/auth/login` — returns `{ token, role, name }`

**Frontend:**
- `LoginView.vue` — email + password form
- Pinia `useAuthStore` — stores token + role + name, persists to `localStorage`
- Vue Router guard — redirect to `/login` if no token; redirect to role-appropriate dashboard after login
- Axios interceptor — attaches `Authorization: Bearer <token>` to every request; on 401 response, clears store and redirects to `/login`
- `AdminDashboard.vue` — shows lecturer list and course list (basic, no dedicated stats endpoint needed yet)

**Done when:** Admin logs in, refreshes browser, stays logged in. Backend returns 401 without token.

---

## Phase 3 — Lecturer Invite & Auth ✅
**Deliverable:** Admin creates an invite link; lecturer opens it, sets password, logs in, sees courses.

**Backend:**
- `POST /api/admin/lecturers/invite` — body: `{ name, email, courseId }`:
  - Create `User` record (role=LECTURER, status=INVITED)
  - Generate UUID invite token, set `inviteExpiresAt = now + 48 hours`
  - Create `LecturerCourseAssignment`
  - Return `{ inviteUrl: "{checkin.base-url}/invite/{token}" }`
- `GET /api/admin/lecturers` — list all lecturers with their assigned courses
- `GET /api/admin/courses` — list all courses (for the invite form dropdown)
- `GET /api/auth/invite/{token}` — validate token (exists + not expired), return `{ name, email }`; return 400 if invalid/expired
- `POST /api/auth/invite/{token}/accept` — body: `{ password }`:
  - Validate token
  - Hash password with BCrypt
  - Set status=ACTIVE, clear `inviteToken` + `inviteExpiresAt`
  - Return JWT same as login
- `GET /api/lecturer/courses` — returns courses assigned to the authenticated lecturer (read `lecturerId` from JWT claims)

**Frontend:**
- `InviteLecturerView.vue` — form (name, email, course dropdown) + "Copy Link" button after invite created; table of existing lecturers + their courses
- `AcceptInviteView.vue` — route `/invite/:token`; loads lecturer info on mount; set password + confirm form; on success redirect to lecturer dashboard
- `LecturerDashboard.vue` — course cards

**Done when:** Admin creates an invite link → open link in new tab → set password → log in → see assigned courses.

---

## Phase 4 — Course & Student Views ✅
**Deliverable:** Lecturer can browse a course, see enrolled students, and see (empty) session history.

**Backend:**
- `GET /api/lecturer/courses/{courseId}/students` — returns list of students: id, name, studentId, email, hasFaceProfile (boolean)
  - Verify the requesting lecturer is assigned to this course before returning data
- `GET /api/lecturer/courses/{courseId}/sessions` — returns sessions with summary: id, classDate, status, presentCount, totalEnrolled

**Frontend:**
- `CourseDetailView.vue` — two tabs:
  - "Students" tab: table (name, student ID, face profile status badge)
  - "Sessions" tab: table (date, present/total, status badge), "Start New Session" button
- Stub `SessionDetailView.vue` — just a placeholder page for now

**Done when:** Lecturer clicks a course, sees students listed, sees empty sessions tab.

---

## Phase 5 — Attendance Sessions & QR Code Generation ✅
**Deliverable:** Lecturer starts a session, a scannable QR code appears on screen.

**Backend:**
- `AttendanceSessionService.createSession(courseId, classDate, lecturerId)`:
  - Check no OPEN session already exists for this course + date
  - Generate UUID `qrToken`
  - Set `expiresAt = now + 15 minutes`
  - Set `createdBy` to the requesting lecturer
  - Set status = OPEN
- `QRCodeService.generateQRCode(sessionToken)`:
  - Build check-in URL: `{checkin.base-url}/checkin/{token}` (reads from `application.properties`)
  - Use ZXing `QRCodeWriter` to render 300×300 PNG
  - Return `byte[]`
- `POST /api/lecturer/courses/{courseId}/sessions` — body: `{ classDate }` — validates lecturer owns course, creates session, returns session object
- `GET /api/lecturer/sessions/{sessionId}/qr` — validates lecturer owns session, returns PNG (content-type: `image/png`)
- `POST /api/lecturer/sessions/{sessionId}/close` — sets status = CLOSED
- `GET /api/lecturer/sessions/{sessionId}` — returns session details

**Frontend:**
- "Start New Session" button on Sessions tab opens a modal with a date picker (defaults to today)
- On create: POST → navigate to `ActiveSessionView`
- `ActiveSessionView.vue`:
  - Displays QR code image (`<img :src="qrUrl">`)
  - Expiry countdown (computed from `expiresAt`)
  - Live check-in list — poll `GET /api/lecturer/sessions/{id}/report` every 5 seconds
  - **When session expires or status becomes CLOSED:** stop polling, show "Session Ended" state with final summary — do not keep polling an expired session
  - "Close Session" button

**Done when:** Lecturer starts a session, QR code appears, phone camera can scan the URL, session is in DB with correct expiry.

---

## Phase 6 — Face Recognition Module ✅
**Deliverable:** Backend can take a face photo, extract an embedding, and correctly match it against enrolled students.

This is the hardest phase. Build and test it completely in isolation before wiring it into any endpoint.

### Model Setup
Download a pretrained face model. Recommended options:
- **OpenFace** (`.caffemodel` + `.prototxt`) — well-documented, good for demos
- **ArcFace ONNX** (`.onnx`) — higher accuracy, slightly more setup

Place model files in `models/` (project root, already gitignored).

### Classes to build (in `com.smartattendance.recognition`)

**`FaceDetector.java`**
- Loads an OpenCV DNN detection model on construction
- `detectAndCrop(Mat image): Mat` — detects face, returns cropped region; returns `null` if no face found
- The `null` return is intentional — callers must handle the no-face case

**`FaceEmbeddingExtractor.java`**
- Loads the face embedding model on construction
- `extractEmbedding(Mat croppedFace): float[]` — preprocesses the face (resize to model input size, normalize), returns embedding vector

**`FaceMatcher.java`** (interface — Strategy pattern)
```java
public interface FaceMatcher {
    MatchResult match(float[] probe, List<StudentEmbedding> candidates);
}
```

**`CosineSimilarityMatcher.java`** (implements FaceMatcher)
```java
public class CosineSimilarityMatcher implements FaceMatcher {
    // threshold read from application.properties via constructor injection
    private final float threshold;

    public MatchResult match(float[] probe, List<StudentEmbedding> candidates) {
        // For each candidate: compute cosine similarity = dot(a,b) / (|a| * |b|)
        // Return best match above threshold, or no-match result
    }
}
```

**`FaceRecognitionService.java`**
```java
public class FaceRecognitionService {
    // Injected via constructor — Strategy pattern means you can swap the matcher
    public MatchResult identifyStudent(byte[] imageBytes, Long courseId) {
        // 1. Decode imageBytes to Mat
        // 2. detector.detectAndCrop() — if null, return MatchResult.noFace()
        // 3. extractor.extractEmbedding(croppedFace)
        // 4. Load all FaceProfiles for students in this course from DB
        // 5. matcher.match(embedding, candidates)
        // 6. Return result
    }
}
```

**Result records:**
```java
public record MatchResult(boolean matched, boolean faceDetected, Long studentId, float confidence) {
    public static MatchResult noFace() { return new MatchResult(false, false, null, 0f); }
    public static MatchResult noMatch() { return new MatchResult(false, true, null, 0f); }
}
public record StudentEmbedding(Long studentId, float[] embedding) {}
```

### Update DataSeeder
On application startup, for each `Student` with a `FaceProfile.referenceImagePath`:
- Load the image file
- Run `FaceDetector` + `FaceEmbeddingExtractor`
- Store the resulting embedding in `FaceProfile.embeddingJson`

### Write JUnit tests first
```java
// FaceRecognitionTest.java
// Test 1: two photos of the SAME person → similarity > threshold
// Test 2: photos of TWO DIFFERENT people → similarity < threshold
// Test 3: image with NO face → MatchResult.faceDetected = false
```

> Note: The similarity threshold (default 0.6) is set in `application.properties` as `face.similarity.threshold`. Tune this during testing — the right value depends on which model you chose.

**Done when:** All three unit tests pass. Do not move to Phase 7 until they do.

---

## Phase 7 — Student Check-in Flow ✅
**Deliverable:** Student scans QR on phone, camera opens, face is captured, they're marked present.

**Backend (these endpoints are permitted without auth — already configured in Phase 2 SecurityConfig):**

`GET /api/checkin/{token}/verify`
- Find session by token
- Return `{ valid: false, reason: "EXPIRED" }` if expired or CLOSED
- Return `{ valid: false, reason: "NOT_FOUND" }` if token doesn't exist
- Return `{ valid: true, courseName, sessionId }` if active

`POST /api/checkin/{token}` (multipart/form-data, field name: `image`)
- Validate token (same checks as verify)
- Call `FaceRecognitionService.identifyStudent(imageBytes, courseId)`
- If `!faceDetected`: return `{ success: false, reason: "NO_FACE_DETECTED" }`
- If `!matched`: return `{ success: false, reason: "NO_MATCH" }`
- If matched: check `AttendanceRecord` doesn't already exist for this student + session
  - If duplicate: return `{ success: true, studentName, alreadyRecorded: true }`
  - Otherwise: save `AttendanceRecord` (method = FACE_SCAN), fire `AttendanceRecordCreatedEvent`
  - Return `{ success: true, studentName, alreadyRecorded: false }`

`AttendanceEventListener.java` — `@EventListener` on `AttendanceRecordCreatedEvent`, logs the check-in. This is the Observer pattern: the check-in service doesn't know or care what happens after it fires the event.

**Frontend (`CheckInView.vue` — public route, no auth required)**

Route: `/checkin/:token`

```
On mount:
  → GET /api/checkin/{token}/verify
  → If invalid: show error screen ("This session has expired" or "Invalid QR code")
  → If valid: show course name + "Start Camera" button

On "Start Camera":
  → navigator.mediaDevices.getUserMedia({ video: { facingMode: 'user' } })
  → If permission denied: show "Camera access is required to check in"
  → Show live feed in <video> element

On "Capture & Check In":
  → Draw current video frame to <canvas>
  → canvas.toBlob() → append to FormData as 'image'
  → POST to /api/checkin/{token}
  → Show spinner while waiting

On response:
  → success: true           → show green checkmark + "Checked in, [name]!"
  → NO_FACE_DETECTED        → show "No face detected — make sure you're centred and well-lit. Try again."
  → NO_MATCH                → show "Face not recognised — try again, or ask your lecturer to mark you manually."
  → alreadyRecorded: true   → show "Already checked in for this session."
```

> **Mobile testing:** Run `ngrok http 5173`, update `checkin.base-url` in `application.properties` to the ngrok HTTPS URL, restart the backend so new QR codes use the ngrok URL. Camera will then work on real phones.

**Done when:** Full end-to-end works on a real phone — scan QR, camera opens, face is captured, "Checked in, [name]!" appears, record is in the database.

---

## Phase 8 — Attendance Dashboard & Manual Override ✅
**Deliverable:** Lecturer can see present/absent per session, correct mistakes, export CSV.

**Backend:**

`GET /api/lecturer/sessions/{sessionId}/report`
- Verify requesting lecturer owns this session (check `createdBy`)
- Return:
  ```json
  {
    "session": { "id", "classDate", "courseName", "status", "expiresAt" },
    "present": [{ "studentId", "name", "studentNumber", "checkInTime", "method" }],
    "absent":  [{ "studentId", "name", "studentNumber" }]
  }
  ```

`POST /api/lecturer/sessions/{sessionId}/override`
- Body: `{ studentId, action: "MARK_PRESENT" | "MARK_ABSENT" }`
- MARK_PRESENT: create `AttendanceRecord` (method = MANUAL) if one doesn't exist
- MARK_ABSENT: delete existing `AttendanceRecord` for this student + session if one exists

`GET /api/lecturer/sessions/{sessionId}/export?format=csv`
- **Factory pattern:**
  ```java
  public interface ReportExporter {
      byte[] export(SessionReportDto report);
      String contentType();
      String filename(SessionReportDto report);
  }

  public class CsvReportExporter implements ReportExporter { ... }

  public class ReportExporterFactory {
      public ReportExporter getExporter(String format) {
          return switch (format.toLowerCase()) {
              case "csv" -> new CsvReportExporter();
              default -> throw new IllegalArgumentException("Unknown format: " + format);
          };
      }
  }
  ```
- CSV columns: Student Name, Student ID, Check-In Time, Method (FACE_SCAN/MANUAL), Status (PRESENT/ABSENT)

**Frontend:**

`SessionDetailView.vue` (wire up the stub from Phase 4):
- Fetch report from `/api/lecturer/sessions/{id}/report`
- Two columns: Present (green badges) | Absent (grey)
- Each entry shows: name, student ID, check-in time, method badge (FACE_SCAN / MANUAL)
- Absent rows have "Mark Present" button; present rows have "Remove" button
- "Export CSV" button → GET export endpoint → trigger browser download
- Manual override calls POST endpoint, then re-fetches the report

Update `ActiveSessionView.vue`:
- Use the same report endpoint for the live polling view (no separate endpoint needed)

**Done when:** Lecturer sees live check-ins, can manually mark present/absent, can download a CSV with correct data.

---

## Phase 9 — Polish & Demo Prep ✅
**Deliverable:** App looks clean, demo flows smoothly, you can answer any question.

### Technical
- Switch `spring.jpa.hibernate.ddl-auto` from `create-drop` to `update` so data survives restarts
- Add `@RestControllerAdvice` global exception handler — return `{ "error": "message" }` instead of stack traces
- Add `@Valid` + `@NotBlank` / `@NotNull` on all request DTOs
- Test the complete flow on a real phone, not just DevTools mobile mode
- Confirm ngrok setup works end-to-end before the demo date

### Frontend
- Nav bar with user name + logout button
- Loading spinners on all async calls
- Disable submit buttons while mutations are in-flight (prevent double-submit)
- Mobile-friendly check-in page — this is the one students use on phones, it must feel smooth
- Simple error page for 404 / unhandled routes

### Seed data for demo
- 2 courses, 15 students each with real reference photos (photos must already be embedded in DB)
- Both lecturer accounts already ACTIVE (no need to do the invite flow during demo)
- 3 past sessions per course with realistic attendance records already in the DB (so the history view looks real)
- At least one session with a mix of FACE_SCAN and MANUAL records

---

## Prepare to Explain

These are the most likely questions in a presentation:

| Question | Your Answer |
|---|---|
| Why Java over C++? | Spring Boot enforces a clean layered architecture naturally; mature ecosystem for JPA, JWT, HTTP; OOP patterns like Repository and Strategy are standard Spring idioms |
| Which OOP patterns did you use? | Repository (one JpaRepository per entity), Strategy (FaceMatcher interface — swap the algorithm without touching the service), Factory (ReportExporterFactory — add PDF later without changing the caller), Observer (Spring ApplicationEvent fired on check-in — decouples the logger from the check-in logic) |
| How does face recognition work? | A pretrained DNN converts a face image into a fixed-length array of floats (an embedding). Two photos of the same person produce embeddings that are close together — measured with cosine similarity. We use a threshold of 0.6: above it is a match, below is not. We use a pretrained model, which is standard practice — the same approach used in production systems. |
| Can a student share the QR with a friend? | The QR token expires in 15 minutes. But even if someone shares it in time, the other person still needs to pass face recognition against the enrolled roster for that specific course. The QR just routes you to the right session — the face match is the actual security gate. |
| Why store embeddings instead of photos? | An embedding is a mathematical representation of a face, not the face itself. You cannot reconstruct someone's photo from an embedding. This is a meaningful privacy improvement — we never store biometric images, only derived data. |
| What would you add with more time? | Liveness detection (a blink prompt to prevent photo spoofing), email alerts to students when attendance drops below a threshold, PDF export, analytics dashboard, proper multi-course student enrollment |

---

## OOP Patterns Summary

| Pattern | Location | Why It's Used Here |
|---|---|---|
| Repository | Every entity has its own `JpaRepository` interface | Keeps all DB logic out of service classes; each entity's queries are in one place |
| Strategy | `FaceMatcher` interface / `CosineSimilarityMatcher` | The matching algorithm can be swapped (e.g., for a better model later) without touching `FaceRecognitionService` |
| Factory | `ReportExporterFactory` | Returns the right exporter (CSV, or PDF in future) by format string; caller doesn't need to know which class it gets |
| Observer | `AttendanceRecordCreatedEvent` (Spring ApplicationEvent) | Check-in service fires an event; the listener logs it independently — they're decoupled, neither knows about the other |

---

## Folder Structure

```
smart-attendance/
  models/                             (gitignored — face model files + reference photos go here)
    faces/
      B00123456.jpg
      ...
    face_detector.caffemodel
    face_embedding.caffemodel

  backend/
    src/main/java/com/smartattendance/
      controller/
        AuthController.java
        AdminController.java
        LecturerController.java
        CheckInController.java
      service/
        AuthService.java
        InviteService.java
        AttendanceSessionService.java
        CheckInService.java
        QRCodeService.java
        FaceRecognitionService.java
      recognition/
        FaceDetector.java
        FaceEmbeddingExtractor.java
        FaceMatcher.java              (interface)
        CosineSimilarityMatcher.java
        MatchResult.java
        StudentEmbedding.java
      repository/
        UserRepository.java
        CourseRepository.java
        StudentRepository.java
        FaceProfileRepository.java
        AttendanceSessionRepository.java
        AttendanceRecordRepository.java
        LecturerCourseAssignmentRepository.java
      model/
        User.java
        Course.java
        Student.java
        FaceProfile.java
        AttendanceSession.java
        AttendanceRecord.java
        LecturerCourseAssignment.java
      dto/
        LoginRequest.java
        LoginResponse.java
        InviteRequest.java
        CheckInResponse.java
        SessionReportDto.java
      event/
        AttendanceRecordCreatedEvent.java
        AttendanceEventListener.java
      export/
        ReportExporter.java           (interface)
        CsvReportExporter.java
        ReportExporterFactory.java
      security/
        JwtService.java
        JwtAuthFilter.java
        SecurityConfig.java
      config/
        DataSeeder.java
    src/main/resources/
      application.properties

  frontend/
    src/
      views/
        LoginView.vue
        AcceptInviteView.vue
        CheckInView.vue               (public — no login required)
        admin/
          AdminDashboard.vue
          InviteLecturerView.vue
        lecturer/
          LecturerDashboard.vue
          CourseDetailView.vue
          ActiveSessionView.vue
          SessionDetailView.vue
      stores/
        auth.js
      router/
        index.js
      services/
        api.js
```

---

## Phase Summary

| Phase | What You Build | Key OOP Pattern | Demo Checkpoint |
|---|---|---|---|
| 0 | Project skeleton + face recognition spike | — | Both apps run; spike loads a model |
| 1 | Data models + seed data | Repository | H2 console shows all tables with rows |
| 2 | Admin login + JWT | — | Admin logs in, stays logged in on refresh |
| 3 | Lecturer invite + auth | — | Invite link → set password → log in |
| 4 | Course and student views | — | Lecturer sees students and empty session history |
| 5 | Attendance session + QR code | — | QR code appears; phone can scan it |
| 6 | Face recognition module | Strategy | Unit tests pass: same person matches, different people don't |
| 7 | Student check-in flow | Observer | End-to-end on real phone: scan QR → face → "Checked in" |
| 8 | Dashboard + CSV export | Factory | Lecturer sees live attendance, can override, downloads CSV |
| 9 | Polish + demo prep | — | Full flow works on phone; seed data looks real |
