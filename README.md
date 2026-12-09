# SmartAttendance

A face recognition attendance system built with Java 21 + Spring Boot 3.3.5 and Vue.js 3, developed as part of the Masters in Applied Computer Science — Software Engineering course at StFX.

## How it works

1. **Lecturer opens a session** — a time-boxed QR code appears on the projector (valid for 15 minutes).
2. **Student scans the QR** — their phone browser opens the check-in page. No app, no login.
3. **Student shows their face** — the system matches the photo against stored embeddings and marks them present in under 2 seconds.

## Roles

| Role | Access |
|---|---|
| Admin | Invite lecturers, create courses, register students with reference photos |
| Lecturer | Open/close sessions, view live attendance, manual override, export reports, view analytics |
| Student | Scan QR + face check-in — no account required |

## Tech Stack

### Backend
| Component | Technology |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 3.3.5 |
| Security | Spring Security + JJWT 0.11.5 (HS256 JWT) |
| ORM | Spring Data JPA / Hibernate |
| Boilerplate | Lombok (`@Builder`, `@Getter`, `@Setter`) |
| QR code | ZXing 3.5.2 |
| PDF export | OpenPDF 1.3.30 |
| Database (dev) | H2 file-based (`jdbc:h2:file:./data/smartattendance`) |
| Database (prod) | PostgreSQL (via `--spring.profiles.active=postgres`) |

### Face Recognition Pipeline
| Stage | Technology |
|---|---|
| Detection | OpenCV Haar cascade (`haarcascade_frontalface_default.xml`) |
| Preprocessing | CLAHE (clip limit 2.0, tile 8x8) |
| Embedding | OpenCV SFace (`face_recognition_sface_2021dec.onnx`) -> 128-dim float vector |
| Matching | Cosine similarity, threshold 0.363 |
| Bindings | JavaCV 1.5.9 / OpenCV 4.7.0 |

Face images are **never stored** — only the 128-float embedding is persisted.

### Frontend
| Component | Technology |
|---|---|
| Framework | Vue.js 3 (Composition API) |
| Build tool | Vite 5 |
| State | Pinia |
| Routing | Vue Router 4 |
| HTTP client | Axios 1.7 |
| Charts | Chart.js |

## OOP Design Patterns

| Pattern | Implementation |
|---|---|
| **Strategy** | `FaceMatcher` interface -> `CosineSimilarityMatcher`; swapping the algorithm requires one new class |
| **Factory** | `ReportExporterFactory` returns `CsvReportExporter` or `PdfReportExporter` by format string |
| **Observer** | `CheckInService` publishes `AttendanceRecordCreatedEvent`; `AttendanceEventListener` (logger) and `EmailNotificationListener` (optional email) subscribe independently |
| **Repository** | 7 Spring Data JPA repository interfaces — one per entity |
| **Builder** | Lombok `@Builder` on all 7 entities; named fluent construction throughout service layer |

## Project Structure

```
smartattendance/
  backend/      Spring Boot application (src/main + src/test)
  frontend/     Vue.js SPA
  models/       Face model files (not committed — see Setup below)
  docs/         Project report and presentation
```

## Setup

### Prerequisites

- **Java 21** — required (Lombok annotation processing breaks on Java 24+)
  ```bash
  brew install openjdk@21
  export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
  ```
- Maven 3.8+ (or use `./mvnw`)
- Node.js 20+

### Face Model Files

Model files are not committed (binary, ~50 MB each). Place them in a `models/` folder at the project root:

```
models/
  haarcascade_frontalface_default.xml
  face_recognition_sface_2021dec.onnx
```

Download sources:
- Haar cascade — ships with OpenCV (`data/haarcascades/`)
- SFace — [OpenCV Zoo](https://github.com/opencv/opencv_zoo/tree/main/models/face_recognition_sface)

The backend starts and all features work without these files. Face recognition returns `NO_FACE_DETECTED` until the models are present.

### Backend

```bash
cd backend
JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home \
  mvn spring-boot:run
```

- API: `http://localhost:8080`
- H2 console: `http://localhost:8080/h2-console` (JDBC URL: `jdbc:h2:file:./data/smartattendance`, no password)

### Frontend

```bash
cd frontend
npm install
npm run dev
```

- App: `http://localhost:5173`

### Environment Variables

| Variable | Description | Default |
|---|---|---|
| `JWT_SECRET` | JWT signing secret | `dev-only-secret-change-before-any-real-use` |
| `DB_URL` | PostgreSQL JDBC URL | *(postgres profile only)* |
| `DB_USERNAME` | PostgreSQL username | *(postgres profile only)* |
| `DB_PASSWORD` | PostgreSQL password | *(postgres profile only)* |
| `spring.mail.host` | SMTP host for email notifications | *(unset = email disabled)* |

### PostgreSQL (production profile)

```bash
export DB_URL=jdbc:postgresql://localhost:5432/smartattendance
export DB_USERNAME=your_user
export DB_PASSWORD=your_password
mvn spring-boot:run -Dspring-boot.run.profiles=postgres
```

### Mobile / Demo Setup

The student check-in page requires HTTPS for camera access on mobile browsers. Use ngrok to tunnel the backend during a demo:

```bash
ngrok http 5173
```

Copy the HTTPS forwarding URL and update `checkin.base-url` in `application.properties` to the ngrok URL, then restart the backend. The Vite dev server proxies all `/api` calls to `localhost:8080` automatically, so the phone gets the Vue app and API calls still reach the backend.

## Seed Data

The application seeds the following on first start (idempotent — safe to restart):

- 1 admin: `admin@smartattendance.com` / `admin123`
- 2 lecturers: `sarah.mitchell@stfx.ca` / `lecturer123`, `james.okafor@stfx.ca` / `lecturer123`
- 2 courses: CSCI-401 Software Engineering, CSCI-301 Data Structures & Algorithms
- 10 students per course with placeholder face profiles
- 3 closed sessions per course with realistic attendance records

## Network Restriction

Check-in endpoints (`/api/checkin/**`) are restricted to campus networks by default:

```
checkin.allowed-networks=141.109.228.0/24,2605:8d80:71e3:1417::/64
```

Set this property to an empty string to disable the restriction (e.g. for local development without campus Wi-Fi).

## Tests

```bash
cd backend
mvn test
```

60 tests across 9 test classes, all passing. Tests run against an in-memory H2 database with no model files required.
