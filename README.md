# SmartAttendance

A face recognition attendance system built with Java Spring Boot and Vue.js, developed as part of the Masters in Applied Computer Science — Software Engineering course at StFX.

## Overview

Lecturers start an attendance session which generates a time-boxed QR code. Students scan the QR code with their phone camera, which opens a web page that captures their face and matches it against enrolled students using face embedding comparison. No student accounts required.

## Roles

| Role | Access |
|---|---|
| Admin | Manages lecturers, courses, and student data |
| Lecturer | Creates sessions, views attendance, manual overrides |
| Student | Scans QR code + face check-in (no login) |

## Tech Stack

| Layer | Technology |
|---|---|
| Backend | Java 17, Spring Boot 3.x, Spring Security, Spring Data JPA |
| Frontend | Vue.js 3, Vite, Pinia, Vue Router |
| Database | H2 (development) |
| Face Recognition | JavaCV, OpenCV DNN (pretrained model, cosine similarity) |
| QR Code | ZXing |
| Auth | JWT |

## OOP Design Patterns

- **Repository** — one `JpaRepository` interface per entity
- **Strategy** — `FaceMatcher` interface / `CosineSimilarityMatcher` implementation
- **Factory** — `ReportExporterFactory` returns the correct exporter by format
- **Observer** — Spring `ApplicationEvent` fired on each check-in, consumed by a logger

## Project Structure

```
smartattendance/
  backend/       Spring Boot application
  frontend/      Vue.js application
  models/        Face model files + reference photos (not committed — see setup)
  BUILD_PLAN.md  Full phased build plan
```

## Setup

### Prerequisites
- **Java 21** (LTS) — required. Java 24+ breaks Lombok annotation processing.
  Install via Homebrew: `brew install openjdk@21`
  Then add to your shell profile: `export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home`
- Maven 3.8+ (or use the included `./mvnw` wrapper)
- Node.js 18+
- A pretrained face model (OpenFace or ArcFace — see BUILD_PLAN.md Phase 6)

### Face Model Files
Model files are not committed to this repository (they are 50–200MB each).
Download your chosen model and place it in a `models/` folder at the project root.
Reference photos for seeded students go in `models/faces/{studentId}.jpg`.

### Backend
```bash
cd backend
mvn spring-boot:run
```

The app starts at `http://localhost:8080`.
H2 console available at `http://localhost:8080/h2-console`.

### Frontend
```bash
cd frontend
npm install
npm run dev
```

The app starts at `http://localhost:5173`.

### Environment Variables
| Variable | Description | Default |
|---|---|---|
| `JWT_SECRET` | JWT signing secret | `dev-only-secret-change-before-any-real-use` |

### Mobile / Demo Setup
The student check-in page requires HTTPS for camera access on mobile browsers.
Use [ngrok](https://ngrok.com) to tunnel the frontend during development:
```bash
ngrok http 5173
```
Then update `checkin.base-url` in `application.properties` to the ngrok HTTPS URL and restart the backend.

## Build Plan

See [BUILD_PLAN.md](./BUILD_PLAN.md) for the full 9-phase implementation plan.
