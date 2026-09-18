<template>
  <div class="page">
    <!-- Header -->
    <header class="page-header">
      <div class="header-content">
        <div class="brand">SmartAttendance</div>
        <div class="header-subtitle">Student Check-in</div>
      </div>
    </header>

    <main class="page-main">

      <!-- VERIFYING: loading spinner while we validate the QR token -->
      <div v-if="state === 'verifying'" class="status-card">
        <div class="spinner" aria-label="Verifying session…"></div>
        <p class="status-message">Verifying session…</p>
      </div>

      <!-- INVALID: session not found or expired -->
      <div v-else-if="state === 'invalid'" class="status-card status-card--error">
        <div class="status-icon status-icon--error">✕</div>
        <h2 class="status-title">{{ invalidTitle }}</h2>
        <p class="status-body">{{ invalidBody }}</p>
      </div>

      <!-- READY: session verified, prompt student to start camera -->
      <div v-else-if="state === 'ready'" class="checkin-card">
        <div class="course-badge">{{ courseName }}</div>
        <h2 class="checkin-title">Ready to check in?</h2>
        <p class="checkin-hint">
          We'll use your camera to verify your identity. Make sure your face is
          centred and well-lit.
        </p>
        <button class="primary-button" @click="startCamera">
          Start Camera
        </button>
      </div>

      <!-- CAMERA: live viewfinder + capture button -->
      <div v-else-if="state === 'camera'" class="checkin-card">
        <div class="course-badge">{{ courseName }}</div>

        <div v-if="cameraError" class="inline-error" role="alert">
          {{ cameraError }}
          <br />
          <button class="retry-link" @click="state = 'ready'">← Back</button>
        </div>

        <template v-else>
          <div class="viewfinder">
            <video ref="videoEl" autoplay playsinline muted class="video-feed"></video>
            <div class="viewfinder-overlay">
              <div class="face-guide"></div>
            </div>
          </div>
          <p class="checkin-hint">Centre your face in the circle and tap the button below.</p>
          <button class="primary-button" @click="captureAndSubmit">
            Capture &amp; Check In
          </button>
        </template>
      </div>

      <!-- SUBMITTING: spinner while waiting for result -->
      <div v-else-if="state === 'submitting'" class="status-card">
        <div class="spinner" aria-label="Checking in…"></div>
        <p class="status-message">Checking in…</p>
      </div>

      <!-- RESULT: show outcome -->
      <div v-else-if="state === 'result'" class="status-card">
        <!-- Success: newly checked in -->
        <template v-if="checkInResult && checkInResult.success && !checkInResult.alreadyRecorded">
          <div class="status-icon status-icon--success">✓</div>
          <h2 class="status-title">Checked in!</h2>
          <p class="status-body">Welcome, {{ checkInResult.studentName }}.</p>
        </template>

        <!-- Success: already recorded -->
        <template v-else-if="checkInResult && checkInResult.success && checkInResult.alreadyRecorded">
          <div class="status-icon status-icon--info">ℹ</div>
          <h2 class="status-title">Already checked in</h2>
          <p class="status-body">
            {{ checkInResult.studentName }}, you're already recorded for this session.
          </p>
        </template>

        <!-- Failure: no face detected -->
        <template v-else-if="checkInResult && checkInResult.reason === 'NO_FACE_DETECTED'">
          <div class="status-icon status-icon--warning">!</div>
          <h2 class="status-title">No face detected</h2>
          <p class="status-body">
            Make sure your face is centred and well-lit, then try again.
          </p>
          <button class="primary-button" @click="retryCamera">Try Again</button>
        </template>

        <!-- Failure: face not recognised -->
        <template v-else-if="checkInResult && checkInResult.reason === 'NO_MATCH'">
          <div class="status-icon status-icon--warning">!</div>
          <h2 class="status-title">Face not recognised</h2>
          <p class="status-body">
            Your face didn't match the enrolled roster. Try again, or ask your
            lecturer to mark you manually.
          </p>
          <button class="primary-button" @click="retryCamera">Try Again</button>
        </template>

        <!-- Failure: session expired between verify and submit -->
        <template v-else-if="checkInResult && checkInResult.reason === 'EXPIRED'">
          <div class="status-icon status-icon--error">✕</div>
          <h2 class="status-title">Session expired</h2>
          <p class="status-body">
            This session has ended. Ask your lecturer to mark you manually.
          </p>
        </template>

        <!-- Fallback: network or unknown error -->
        <template v-else>
          <div class="status-icon status-icon--error">✕</div>
          <h2 class="status-title">Something went wrong</h2>
          <p class="status-body">
            Could not complete check-in. Please try again or ask your lecturer for help.
          </p>
          <button class="primary-button" @click="retryCamera">Try Again</button>
        </template>
      </div>

    </main>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const token = route.params.token

// ── State machine ────────────────────────────────────────────────────────────
// States: verifying → ready | invalid → camera → submitting → result
const state = ref('verifying')

// Session info (populated after successful verify)
const courseName = ref('')

// Camera
const videoEl = ref(null)
const cameraError = ref('')
let cameraStream = null

// Result
const checkInResult = ref(null)

// ── Computed labels for the invalid state ────────────────────────────────────
const invalidReason = ref('')
const invalidTitle = computed(() =>
  invalidReason.value === 'EXPIRED' ? 'Session Expired' : 'Invalid QR Code'
)
const invalidBody = computed(() =>
  invalidReason.value === 'EXPIRED'
    ? 'This session has ended. Ask your lecturer if you need to be marked as present.'
    : 'This QR code is not recognised. Please scan the QR code shown by your lecturer.'
)

// ── Verify token on mount ────────────────────────────────────────────────────
async function verifySession() {
  try {
    const response = await fetch(`/api/checkin/${token}/verify`)
    const data = await response.json()

    if (data.valid) {
      courseName.value = data.courseName
      state.value = 'ready'
    } else {
      invalidReason.value = data.reason
      state.value = 'invalid'
    }
  } catch {
    invalidReason.value = 'NOT_FOUND'
    state.value = 'invalid'
  }
}

// ── Camera lifecycle ─────────────────────────────────────────────────────────
async function startCamera() {
  cameraError.value = ''
  state.value = 'camera'

  try {
    cameraStream = await navigator.mediaDevices.getUserMedia({
      video: { facingMode: 'user', width: { ideal: 640 }, height: { ideal: 480 } },
    })
    // Attach stream to the <video> element once it's in the DOM
    if (videoEl.value) {
      videoEl.value.srcObject = cameraStream
    }
  } catch {
    cameraError.value = 'Camera access is required to check in. Please allow camera access and try again.'
  }
}

function stopCameraStream() {
  if (cameraStream) {
    cameraStream.getTracks().forEach((track) => track.stop())
    cameraStream = null
  }
}

// ── Capture current video frame and POST to backend ─────────────────────────
function captureAndSubmit() {
  if (!videoEl.value) return

  // Capture the current frame synchronously before stopping the stream
  const canvas = document.createElement('canvas')
  canvas.width  = videoEl.value.videoWidth  || 640
  canvas.height = videoEl.value.videoHeight || 480
  const ctx = canvas.getContext('2d')
  if (!ctx) {
    checkInResult.value = null
    state.value = 'result'
    return
  }
  ctx.drawImage(videoEl.value, 0, 0)

  // Stop stream now — frame is already captured on the canvas
  stopCameraStream()
  state.value = 'submitting'

  canvas.toBlob(async (blob) => {
    if (!blob) {
      checkInResult.value = null  // triggers fallback error template
      state.value = 'result'
      return
    }

    const formData = new FormData()
    formData.append('image', blob, 'capture.jpg')

    try {
      const response = await fetch(`/api/checkin/${token}`, {
        method: 'POST',
        body: formData,
        // No Content-Type header — browser sets multipart/form-data with boundary automatically
      })
      checkInResult.value = await response.json()
    } catch {
      checkInResult.value = null  // triggers fallback error template
    }

    state.value = 'result'
  }, 'image/jpeg', 0.85)
}

// ── Try again — restart camera for another attempt ───────────────────────────
function retryCamera() {
  checkInResult.value = null
  startCamera()
}

// ── Cleanup ───────────────────────────────────────────────────────────────────
onUnmounted(stopCameraStream)

// Kick off verification once the component is mounted
onMounted(() => {
  verifySession()
})
</script>

<style scoped>
/* ── Layout ────────────────────────────────────────────────────────────────── */
.page {
  min-height: 100vh;
  background: #f5f7fa;
  display: flex;
  flex-direction: column;
}

.page-header {
  background: linear-gradient(135deg, #4f46e5 0%, #7c3aed 100%);
  color: #fff;
  padding: 1.25rem 1.5rem;
}

.header-content {
  max-width: 480px;
  margin: 0 auto;
}

.brand {
  font-size: 1rem;
  font-weight: 600;
  letter-spacing: -0.01em;
}

.header-subtitle {
  font-size: 0.8rem;
  color: rgba(255, 255, 255, 0.75);
  margin-top: 0.1rem;
}

.page-main {
  flex: 1;
  display: flex;
  align-items: flex-start;
  justify-content: center;
  padding: 2rem 1rem;
}

/* ── Cards ─────────────────────────────────────────────────────────────────── */
.checkin-card,
.status-card {
  background: #fff;
  border-radius: 12px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.08);
  padding: 2rem 1.75rem;
  width: 100%;
  max-width: 400px;
  text-align: center;
}

.status-card--error {
  border: 1px solid #fecaca;
}

/* ── Course badge ───────────────────────────────────────────────────────────── */
.course-badge {
  display: inline-block;
  background: #ede9fe;
  color: #5b21b6;
  font-size: 0.78rem;
  font-weight: 600;
  padding: 0.2rem 0.65rem;
  border-radius: 999px;
  margin-bottom: 1.25rem;
}

/* ── Check-in card text ─────────────────────────────────────────────────────── */
.checkin-title {
  font-size: 1.2rem;
  font-weight: 600;
  color: #111827;
  margin: 0 0 0.6rem;
}

.checkin-hint {
  font-size: 0.875rem;
  color: #6b7280;
  line-height: 1.6;
  margin: 0 0 1.5rem;
}

/* ── Viewfinder ─────────────────────────────────────────────────────────────── */
.viewfinder {
  position: relative;
  width: 100%;
  aspect-ratio: 1;
  border-radius: 12px;
  overflow: hidden;
  background: #000;
  margin-bottom: 1rem;
}

.video-feed {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transform: scaleX(-1); /* mirror — more natural for front camera */
}

.viewfinder-overlay {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  pointer-events: none;
}

/* Subtle oval guide to help students centre their face */
.face-guide {
  width: 58%;
  height: 72%;
  border: 2.5px solid rgba(255, 255, 255, 0.65);
  border-radius: 50%;
  box-shadow: 0 0 0 9999px rgba(0, 0, 0, 0.25);
}

/* ── Primary button ──────────────────────────────────────────────────────────── */
.primary-button {
  width: 100%;
  padding: 0.75rem 1rem;
  background: #4f46e5;
  color: #fff;
  border: none;
  border-radius: 8px;
  font-size: 1rem;
  font-weight: 500;
  cursor: pointer;
  transition: background 0.15s;
}
.primary-button:hover:not(:disabled) { background: #4338ca; }
.primary-button:disabled { opacity: 0.55; cursor: not-allowed; }

/* ── Status icons ───────────────────────────────────────────────────────────── */
.status-icon {
  width: 60px;
  height: 60px;
  border-radius: 50%;
  font-size: 1.5rem;
  display: flex;
  align-items: center;
  justify-content: center;
  margin: 0 auto 1.25rem;
}

.status-icon--success { background: #dcfce7; color: #15803d; }
.status-icon--info    { background: #dbeafe; color: #1d4ed8; }
.status-icon--warning { background: #fef9c3; color: #854d0e; }
.status-icon--error   { background: #fee2e2; color: #b91c1c; }

.status-title {
  font-size: 1.15rem;
  font-weight: 600;
  color: #111827;
  margin: 0 0 0.5rem;
}

.status-body {
  font-size: 0.9rem;
  color: #6b7280;
  line-height: 1.6;
  margin: 0 0 1.5rem;
}

.status-message {
  color: #6b7280;
  font-size: 0.9rem;
  margin: 0.75rem 0 0;
}

/* ── Spinner ─────────────────────────────────────────────────────────────────── */
.spinner {
  width: 36px;
  height: 36px;
  border: 3px solid #e5e7eb;
  border-top-color: #4f46e5;
  border-radius: 50%;
  animation: spin 0.75s linear infinite;
  margin: 0 auto;
}

@keyframes spin {
  to { transform: rotate(360deg); }
}

/* ── Error / info inline ─────────────────────────────────────────────────────── */
.inline-error {
  background: #fef2f2;
  border: 1px solid #fecaca;
  color: #b91c1c;
  border-radius: 8px;
  padding: 0.75rem 1rem;
  font-size: 0.875rem;
  line-height: 1.5;
  text-align: left;
  margin-bottom: 1rem;
}

.retry-link {
  background: none;
  border: none;
  color: #4f46e5;
  font-size: 0.875rem;
  font-weight: 500;
  cursor: pointer;
  padding: 0;
  margin-top: 0.4rem;
  display: inline-block;
}
.retry-link:hover { text-decoration: underline; }

/* ── Responsive ──────────────────────────────────────────────────────────────── */
@media (max-width: 440px) {
  .page-main { padding: 1rem 0.75rem; }
  .checkin-card, .status-card { padding: 1.5rem 1.25rem; }
}
</style>
