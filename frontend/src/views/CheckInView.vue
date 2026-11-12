<template>
  <div class="checkin-page">
    <header class="checkin-topbar">
      <div class="checkin-brand">
        <div class="checkin-logo">
          <GraduationCap :size="16" color="#fff" />
        </div>
        <span>SmartAttendance</span>
      </div>
      <span class="checkin-sub">Student Check-in</span>
    </header>

    <main class="checkin-main">

      <div v-if="state === 'verifying'" class="checkin-card center-card">
        <div class="spin-lg"></div>
        <p class="state-msg">Verifying session…</p>
      </div>

      <div v-else-if="state === 'invalid'" class="checkin-card center-card">
        <template v-if="invalidReason === 'NETWORK_RESTRICTED'">
          <div class="state-icon warning-icon">
            <WifiOff :size="28" />
          </div>
          <h2 class="state-title">Not on school Wi-Fi</h2>
          <p class="state-body">Check-in requires a connection to the university network. Connect to the school Wi-Fi and scan the QR code again.</p>
        </template>
        <template v-else>
          <div class="state-icon error-icon">
            <XCircle :size="28" />
          </div>
          <h2 class="state-title">{{ invalidTitle }}</h2>
          <p class="state-body">{{ invalidBody }}</p>
        </template>
      </div>

      <div v-else-if="state === 'ready'" class="checkin-card">
        <span class="course-pill">{{ courseName }}</span>
        <h2 class="state-title" style="margin-top: 0.5rem;">Ready to check in?</h2>
        <p class="state-body">
          We'll use your camera to verify your identity. Make sure your face is centred and well-lit.
        </p>
        <button class="checkin-btn" @click="startCamera">
          <Camera :size="18" />
          Start Camera
        </button>
      </div>

      <div v-else-if="state === 'camera'" class="checkin-card">
        <span class="course-pill">{{ courseName }}</span>

        <div v-if="cameraError" class="camera-error">
          <AlertTriangle :size="16" />
          {{ cameraError }}
          <button class="link-btn" @click="state = 'ready'">← Go back</button>
        </div>

        <template v-else>
          <div class="viewfinder">
            <video ref="videoEl" autoplay playsinline muted class="video-feed"></video>
            <div class="viewfinder-overlay">
              <div class="face-guide"></div>
            </div>
          </div>
          <p class="state-body" style="margin: 0.75rem 0 1rem;">Centre your face in the oval and tap the button.</p>
          <button class="checkin-btn" @click="captureAndSubmit">
            <ScanFace :size="18" />
            Capture &amp; Check In
          </button>
        </template>
      </div>

      <div v-else-if="state === 'submitting'" class="checkin-card center-card">
        <div class="spin-lg"></div>
        <p class="state-msg">Verifying your identity…</p>
      </div>

      <div v-else-if="state === 'result'" class="checkin-card center-card">
        <template v-if="checkInResult?.success && !checkInResult?.alreadyRecorded">
          <div class="state-icon success-icon">
            <CheckCircle2 :size="28" />
          </div>
          <h2 class="state-title">Checked in!</h2>
          <p class="state-body">Welcome, {{ checkInResult.studentName }}.</p>
        </template>

        <template v-else-if="checkInResult?.success && checkInResult?.alreadyRecorded">
          <div class="state-icon info-icon">
            <Info :size="28" />
          </div>
          <h2 class="state-title">Already checked in</h2>
          <p class="state-body">{{ checkInResult.studentName }}, you're already recorded for this session.</p>
        </template>

        <template v-else-if="checkInResult?.reason === 'NO_FACE_DETECTED'">
          <div class="state-icon warning-icon">
            <AlertTriangle :size="28" />
          </div>
          <h2 class="state-title">No face detected</h2>
          <p class="state-body">Make sure your face is centred and well-lit, then try again.</p>
          <button class="checkin-btn" @click="retryCamera">Try Again</button>
        </template>

        <template v-else-if="checkInResult?.reason === 'NO_MATCH'">
          <div class="state-icon warning-icon">
            <UserX :size="28" />
          </div>
          <h2 class="state-title">Face not recognised</h2>
          <p class="state-body">Your face didn't match the enrolled roster. Try again or ask your lecturer to mark you manually.</p>
          <button class="checkin-btn" @click="retryCamera">Try Again</button>
        </template>

        <template v-else-if="checkInResult?.reason === 'EXPIRED'">
          <div class="state-icon error-icon">
            <XCircle :size="28" />
          </div>
          <h2 class="state-title">Session expired</h2>
          <p class="state-body">This session has ended. Ask your lecturer to mark you manually.</p>
        </template>

        <template v-else>
          <div class="state-icon error-icon">
            <XCircle :size="28" />
          </div>
          <h2 class="state-title">Something went wrong</h2>
          <p class="state-body">Could not complete check-in. Please try again or ask your lecturer for help.</p>
          <button class="checkin-btn" @click="retryCamera">Try Again</button>
        </template>
      </div>

    </main>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRoute } from 'vue-router'
import {
  GraduationCap, Camera, ScanFace, CheckCircle2, XCircle,
  AlertTriangle, Info, UserX, WifiOff
} from 'lucide-vue-next'

const route = useRoute()
const token = route.params.token

const state      = ref('verifying')
const courseName = ref('')

const videoEl   = ref(null)
const cameraError = ref('')
let cameraStream  = null

const checkInResult = ref(null)
const invalidReason = ref('')

const invalidTitle = computed(() =>
  invalidReason.value === 'EXPIRED' ? 'Session Expired' : 'Invalid QR Code'
)
const invalidBody = computed(() =>
  invalidReason.value === 'EXPIRED'
    ? 'This session has ended. Ask your lecturer if you need to be marked as present.'
    : 'This QR code is not recognised. Please scan the QR code shown by your lecturer.'
)

async function verifySession() {
  try {
    const response = await fetch(`/api/checkin/${token}/verify`)
    const data     = await response.json()
    if (data.valid) {
      courseName.value = data.courseName
      state.value      = 'ready'
    } else {
      invalidReason.value = data.reason
      state.value         = 'invalid'
    }
  } catch {
    invalidReason.value = 'NOT_FOUND'
    state.value         = 'invalid'
  }
}

async function startCamera() {
  cameraError.value = ''
  state.value       = 'camera'
  try {
    cameraStream = await navigator.mediaDevices.getUserMedia({
      video: { facingMode: 'user', width: { ideal: 640 }, height: { ideal: 480 } },
    })
    if (videoEl.value) videoEl.value.srcObject = cameraStream
  } catch {
    cameraError.value = 'Camera access is required to check in. Please allow camera access and try again.'
  }
}

function stopCameraStream() {
  if (cameraStream) { cameraStream.getTracks().forEach(t => t.stop()); cameraStream = null }
}

function captureAndSubmit() {
  if (!videoEl.value) return
  const canvas = document.createElement('canvas')
  canvas.width  = videoEl.value.videoWidth  || 640
  canvas.height = videoEl.value.videoHeight || 480
  const ctx = canvas.getContext('2d')
  if (!ctx) { checkInResult.value = null; state.value = 'result'; return }
  ctx.drawImage(videoEl.value, 0, 0)
  stopCameraStream()
  state.value = 'submitting'
  canvas.toBlob(async (blob) => {
    if (!blob) { checkInResult.value = null; state.value = 'result'; return }
    const formData = new FormData()
    formData.append('image', blob, 'capture.jpg')
    try {
      const response = await fetch(`/api/checkin/${token}`, { method: 'POST', body: formData })
      checkInResult.value = await response.json()
    } catch {
      checkInResult.value = null
    }
    state.value = 'result'
  }, 'image/jpeg', 0.85)
}

function retryCamera() {
  checkInResult.value = null
  startCamera()
}

onUnmounted(stopCameraStream)
onMounted(verifySession)
</script>

<style scoped>
/* ── Page layout ──────────────────────────────── */
.checkin-page {
  min-height: 100vh;
  background: var(--bg);
  display: flex;
  flex-direction: column;
}

/* ── Top bar ──────────────────────────────────── */
.checkin-topbar {
  background: var(--sidebar-bg);
  padding: 0.875rem 1.25rem;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.checkin-brand {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  font-size: 0.875rem;
  font-weight: 600;
  color: #f1f5f9;
}

.checkin-logo {
  width: 26px;
  height: 26px;
  background: var(--primary);
  border-radius: 6px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.checkin-sub {
  font-size: var(--text-xs);
  color: var(--sidebar-text);
}

/* ── Main ─────────────────────────────────────── */
.checkin-main {
  flex: 1;
  display: flex;
  align-items: flex-start;
  justify-content: center;
  padding: 2rem 1rem;
}

/* ── Cards ────────────────────────────────────── */
.checkin-card {
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: var(--radius-xl);
  padding: 2rem 1.75rem;
  width: 100%;
  max-width: 400px;
  box-shadow: var(--shadow-md);
}

.center-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
}

/* ── Course pill ──────────────────────────────── */
.course-pill {
  display: inline-block;
  background: var(--primary-surface);
  color: var(--primary);
  font-size: 0.75rem;
  font-weight: 600;
  padding: 0.25rem 0.75rem;
  border-radius: var(--radius-full);
  border: 1px solid var(--primary-border);
  margin-bottom: 0.875rem;
}

/* ── State content ────────────────────────────── */
.state-title {
  font-size: 1.25rem;
  font-weight: 700;
  color: var(--text);
  margin: 0 0 0.5rem;
  letter-spacing: -0.01em;
}

.state-body {
  font-size: var(--text-sm);
  color: var(--text-secondary);
  line-height: 1.65;
  margin: 0 0 1.5rem;
}

.state-msg {
  font-size: var(--text-sm);
  color: var(--text-secondary);
  margin: 0.875rem 0 0;
}

/* ── State icons ──────────────────────────────── */
.state-icon {
  width: 60px;
  height: 60px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  margin: 0 auto 1.25rem;
  border: 1px solid;
}

.success-icon { background: var(--success-bg); color: var(--success); border-color: var(--success-border); }
.error-icon   { background: var(--error-bg);   color: var(--error);   border-color: var(--error-border);   }
.warning-icon { background: var(--warning-bg); color: var(--warning); border-color: var(--warning-border); }
.info-icon    { background: var(--info-bg);    color: var(--info);    border-color: var(--info-border);    }

/* ── Viewfinder ───────────────────────────────── */
.viewfinder {
  position: relative;
  width: 100%;
  aspect-ratio: 1;
  border-radius: var(--radius-lg);
  overflow: hidden;
  background: #000;
  margin-bottom: 0.25rem;
}

.video-feed {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transform: scaleX(-1);
}

.viewfinder-overlay {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  pointer-events: none;
}

.face-guide {
  width: 58%;
  height: 72%;
  border: 2.5px solid rgba(255,255,255,0.7);
  border-radius: 50%;
  box-shadow: 0 0 0 9999px rgba(0,0,0,0.3);
}

/* ── Camera error ─────────────────────────────── */
.camera-error {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 0.5rem;
  text-align: center;
  padding: 1.5rem;
  background: var(--error-bg);
  border: 1px solid var(--error-border);
  border-radius: var(--radius);
  color: var(--error-text);
  font-size: var(--text-sm);
  margin-bottom: 1rem;
}

.link-btn {
  background: none;
  border: none;
  color: var(--primary);
  font-size: var(--text-sm);
  font-weight: 500;
  cursor: pointer;
  padding: 0;
  margin-top: 0.25rem;
  font-family: var(--font);
}
.link-btn:hover { text-decoration: underline; }

/* ── Primary action button ────────────────────── */
.checkin-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 0.5rem;
  width: 100%;
  padding: 0.75rem;
  background: var(--primary);
  color: #fff;
  border: none;
  border-radius: var(--radius);
  font-size: var(--text-base);
  font-weight: 500;
  font-family: var(--font);
  cursor: pointer;
  transition: background 0.15s;
}
.checkin-btn:hover { background: var(--primary-dark); }

/* ── Spinner ──────────────────────────────────── */
.spin-lg {
  width: 40px;
  height: 40px;
  border: 3px solid var(--border);
  border-top-color: var(--primary);
  border-radius: 50%;
  animation: spin 0.75s linear infinite;
  margin-bottom: 0.25rem;
}
@keyframes spin { to { transform: rotate(360deg); } }

/* ── Responsive ───────────────────────────────── */
@media (max-width: 440px) {
  .checkin-main  { padding: 1rem 0.75rem; }
  .checkin-card  { padding: 1.5rem 1.25rem; }
}
</style>
