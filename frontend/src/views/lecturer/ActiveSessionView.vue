<template>
  <div class="page">
    <header class="page-header">
      <div class="header-content">
        <div>
          <div class="header-top">
            <router-link
              v-if="session"
              :to="{ name: 'course-detail', params: { courseId: session.courseId }, query: { name: session.courseName, code: session.courseCode } }"
              class="back-link"
            >← Back to Course</router-link>
            <router-link v-else :to="{ name: 'lecturer-dashboard' }" class="back-link">← My Courses</router-link>
          </div>
          <h1>Active Session</h1>
          <p class="subtitle">
            <span v-if="session" class="header-code-badge">{{ session.courseCode }}</span>
            <span v-if="session" class="header-date"> — {{ formatDate(session.classDate) }}</span>
          </p>
        </div>
        <button class="logout-button" @click="logout">Sign out</button>
      </div>
    </header>

    <main class="page-main">
      <!-- Loading -->
      <div v-if="loading" class="center-message">Loading session…</div>

      <!-- Error -->
      <div v-else-if="loadError" class="error-message" role="alert">
        Could not load session.
        <button class="retry-link" @click="loadSession">Try again</button>
      </div>

      <!-- Session ended -->
      <div v-else-if="sessionEnded" class="ended-card">
        <div class="ended-icon">✓</div>
        <h2>Session Ended</h2>
        <p class="ended-sub">{{ presentCount }} student{{ presentCount !== 1 ? 's' : '' }} checked in</p>
        <router-link
          :to="{ name: 'session-detail', params: { sessionId: sessionId } }"
          class="view-report-link"
        >View full report →</router-link>
      </div>

      <!-- Active session layout -->
      <div v-else-if="session" class="session-layout">
        <!-- QR code card -->
        <section class="card qr-card">
          <div class="card-header">
            <h2>QR Code</h2>
            <span class="countdown" :class="{ 'countdown-urgent': secondsLeft <= 60 && secondsLeft > 0 }">
              <span v-if="secondsLeft > 0">Expires in {{ countdownDisplay }}</span>
              <span v-else class="expired-label">Expired</span>
            </span>
          </div>

          <div class="qr-area">
            <img v-if="qrObjectUrl" :src="qrObjectUrl" alt="Session QR Code" class="qr-image" />
            <div v-else-if="qrLoading" class="qr-placeholder">Loading QR…</div>
            <div v-else class="qr-placeholder qr-error">Failed to load QR</div>
          </div>

          <p class="qr-hint">Students scan this code to check in. It expires 15 minutes after creation.</p>

          <button
            class="close-session-button"
            :disabled="closing"
            @click="closeSession"
          >
            {{ closing ? 'Closing…' : 'Close Session' }}
          </button>
          <div v-if="closeError" class="inline-error">{{ closeError }}</div>
        </section>

        <!-- Live attendees card -->
        <section class="card attendees-card">
          <div class="card-header">
            <h2>Checked In</h2>
            <span class="count-badge">{{ presentCount }} present</span>
          </div>

          <div v-if="reportLoading && presentCount === 0" class="empty-state">
            Waiting for check-ins…
          </div>

          <div v-else-if="present.length === 0" class="empty-state">
            No check-ins yet — share the QR code with your students.
          </div>

          <ul v-else class="attendee-list">
            <li v-for="record in present" :key="record.studentId" class="attendee-row">
              <span class="attendee-name">{{ record.name }}</span>
              <span class="attendee-meta">
                <span class="badge" :class="record.method === 'FACE_SCAN' ? 'badge-green' : 'badge-blue'">
                  {{ record.method === 'FACE_SCAN' ? 'Face scan' : 'Manual' }}
                </span>
                <span class="attendee-time">{{ formatTime(record.checkInTime) }}</span>
              </span>
            </li>
          </ul>
        </section>
      </div>
    </main>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '../../stores/auth.js'
import api from '../../services/api.js'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

const sessionId = route.params.sessionId

// Session state
const session = ref(null)
const loading = ref(true)
const loadError = ref(false)

// QR code
const qrObjectUrl = ref(null)
const qrLoading = ref(true)

// Live report polling
const present = ref([])
const reportLoading = ref(false)
const sessionEnded = ref(false)

// Close session
const closing = ref(false)
const closeError = ref('')

// Countdown
const secondsLeft = ref(0)
let countdownTimer = null
let pollTimer = null

const presentCount = computed(() => present.value.length)

const countdownDisplay = computed(() => {
  const m = Math.floor(secondsLeft.value / 60).toString().padStart(2, '0')
  const s = (secondsLeft.value % 60).toString().padStart(2, '0')
  return `${m}:${s}`
})

async function loadSession() {
  loading.value = true
  loadError.value = false
  try {
    const { data } = await api.get(`/lecturer/sessions/${sessionId}`)
    session.value = data

    if (data.status === 'CLOSED') {
      sessionEnded.value = true
      await fetchReport()
      return
    }

    // Compute countdown from expiresAt
    startCountdown(data.expiresAt)

    // Load QR image as blob (Authorization header required)
    loadQrCode()

    // Start live polling
    await fetchReport()
    startPolling()
  } catch {
    loadError.value = true
  } finally {
    loading.value = false
  }
}

function startCountdown(expiresAt) {
  const expiry = new Date(expiresAt).getTime()
  const tick = () => {
    const remaining = Math.max(0, Math.floor((expiry - Date.now()) / 1000))
    secondsLeft.value = remaining
    if (remaining === 0) {
      stopTimers()
      // Mark expired — show ended state after one final report fetch
      fetchReport().then(() => { sessionEnded.value = true })
    }
  }
  tick()
  countdownTimer = setInterval(tick, 1000)
}

async function loadQrCode() {
  qrLoading.value = true
  try {
    const response = await api.get(`/lecturer/sessions/${sessionId}/qr`, {
      responseType: 'blob',
    })
    // Revoke previous URL if any
    if (qrObjectUrl.value) URL.revokeObjectURL(qrObjectUrl.value)
    qrObjectUrl.value = URL.createObjectURL(response.data)
  } catch {
    // qrObjectUrl stays null — template shows error message
  } finally {
    qrLoading.value = false
  }
}

async function fetchReport() {
  reportLoading.value = true
  try {
    const { data } = await api.get(`/lecturer/sessions/${sessionId}/report`)
    present.value = data.present

    // Stop polling if session was closed server-side
    if (data.session.status === 'CLOSED') {
      stopTimers()
      sessionEnded.value = true
    }
  } catch {
    // Silently ignore polling errors — stale data is acceptable
  } finally {
    reportLoading.value = false
  }
}

function startPolling() {
  pollTimer = setInterval(fetchReport, 5000)
}

function stopTimers() {
  if (countdownTimer) { clearInterval(countdownTimer); countdownTimer = null }
  if (pollTimer) { clearInterval(pollTimer); pollTimer = null }
}

async function closeSession() {
  closing.value = true
  closeError.value = ''
  try {
    await api.post(`/lecturer/sessions/${sessionId}/close`)
    stopTimers()
    await fetchReport()
    sessionEnded.value = true
  } catch {
    closeError.value = 'Failed to close session. Please try again.'
  } finally {
    closing.value = false
  }
}

function formatDate(dateStr) {
  const date = new Date(dateStr + 'T00:00:00')
  return date.toLocaleDateString('en-US', { year: 'numeric', month: 'short', day: 'numeric' })
}

function formatTime(dateTimeStr) {
  return new Date(dateTimeStr).toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit' })
}

function logout() {
  authStore.clearAuth()
  router.push({ name: 'login' })
}

onMounted(loadSession)

onUnmounted(() => {
  stopTimers()
  if (qrObjectUrl.value) URL.revokeObjectURL(qrObjectUrl.value)
})
</script>

<style scoped>
.page {
  min-height: 100vh;
  background: #f5f7fa;
}

.page-header {
  background: linear-gradient(135deg, #4f46e5 0%, #7c3aed 100%);
  color: #fff;
  padding: 1.5rem 2rem;
}

.header-content {
  max-width: 960px;
  margin: 0 auto;
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
}

.header-top { margin-bottom: 0.4rem; }

.back-link {
  color: rgba(255, 255, 255, 0.8);
  text-decoration: none;
  font-size: 0.85rem;
}
.back-link:hover { color: #fff; }

.header-content h1 {
  font-size: 1.4rem;
  font-weight: 600;
  margin: 0 0 0.3rem;
}

.subtitle { margin: 0; font-size: 0.9rem; }

.header-code-badge {
  display: inline-block;
  background: rgba(255, 255, 255, 0.2);
  color: #fff;
  font-size: 0.75rem;
  font-weight: 600;
  padding: 0.15rem 0.5rem;
  border-radius: 4px;
}

.header-date { color: rgba(255, 255, 255, 0.85); }

.logout-button {
  background: rgba(255, 255, 255, 0.15);
  border: 1px solid rgba(255, 255, 255, 0.35);
  color: #fff;
  padding: 0.45rem 0.9rem;
  border-radius: 6px;
  font-size: 0.875rem;
  font-weight: 500;
  cursor: pointer;
  transition: background 0.15s;
  white-space: nowrap;
  margin-top: 0.25rem;
}
.logout-button:hover { background: rgba(255, 255, 255, 0.25); }

.page-main {
  max-width: 960px;
  margin: 2rem auto;
  padding: 0 2rem;
}

.center-message {
  text-align: center;
  color: #6b7280;
  padding: 4rem;
}

/* Session layout — two columns on wide screens */
.session-layout {
  display: grid;
  grid-template-columns: 340px 1fr;
  gap: 1.5rem;
  align-items: start;
}

@media (max-width: 680px) {
  .session-layout { grid-template-columns: 1fr; }
}

/* Cards */
.card {
  background: #fff;
  border-radius: 10px;
  box-shadow: 0 1px 6px rgba(0, 0, 0, 0.07);
  padding: 1.75rem;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 1.25rem;
}

.card-header h2 {
  font-size: 1.05rem;
  font-weight: 600;
  color: #111827;
  margin: 0;
}

/* Countdown */
.countdown {
  font-size: 0.85rem;
  font-weight: 600;
  color: #4f46e5;
  background: #ede9fe;
  padding: 0.2rem 0.6rem;
  border-radius: 999px;
}

.countdown-urgent {
  color: #b91c1c;
  background: #fee2e2;
}

.expired-label { color: #b91c1c; }

/* QR */
.qr-area {
  display: flex;
  justify-content: center;
  margin-bottom: 1rem;
}

.qr-image {
  width: 260px;
  height: 260px;
  border: 1px solid #e5e7eb;
  border-radius: 6px;
}

.qr-placeholder {
  width: 260px;
  height: 260px;
  background: #f3f4f6;
  border-radius: 6px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #9ca3af;
  font-size: 0.875rem;
}

.qr-error { color: #b91c1c; }

.qr-hint {
  font-size: 0.8rem;
  color: #6b7280;
  text-align: center;
  margin-bottom: 1.25rem;
  line-height: 1.5;
}

.close-session-button {
  width: 100%;
  padding: 0.6rem;
  background: #fef2f2;
  border: 1px solid #fecaca;
  color: #b91c1c;
  border-radius: 6px;
  font-size: 0.875rem;
  font-weight: 500;
  cursor: pointer;
  transition: background 0.15s;
}
.close-session-button:hover:not(:disabled) { background: #fee2e2; }
.close-session-button:disabled { opacity: 0.6; cursor: not-allowed; }

.inline-error {
  margin-top: 0.5rem;
  font-size: 0.8rem;
  color: #b91c1c;
  text-align: center;
}

/* Attendees */
.count-badge {
  font-size: 0.8rem;
  font-weight: 500;
  color: #6b7280;
  background: #f3f4f6;
  padding: 0.2rem 0.6rem;
  border-radius: 999px;
}

.attendee-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 0;
}

.attendee-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0.75rem 0;
  border-bottom: 1px solid #f3f4f6;
}
.attendee-row:last-child { border-bottom: none; }

.attendee-name {
  font-size: 0.9rem;
  color: #111827;
  font-weight: 500;
}

.attendee-meta {
  display: flex;
  align-items: center;
  gap: 0.5rem;
}

.attendee-time {
  font-size: 0.8rem;
  color: #9ca3af;
}

/* Badges */
.badge {
  display: inline-block;
  padding: 0.15rem 0.5rem;
  border-radius: 999px;
  font-size: 0.72rem;
  font-weight: 600;
}
.badge-green { background: #dcfce7; color: #15803d; }
.badge-blue  { background: #dbeafe; color: #1d4ed8; }

/* Ended state */
.ended-card {
  background: #fff;
  border-radius: 10px;
  box-shadow: 0 1px 6px rgba(0, 0, 0, 0.07);
  padding: 3rem;
  text-align: center;
}

.ended-icon {
  width: 56px;
  height: 56px;
  background: #dcfce7;
  color: #15803d;
  border-radius: 50%;
  font-size: 1.5rem;
  display: flex;
  align-items: center;
  justify-content: center;
  margin: 0 auto 1rem;
}

.ended-card h2 {
  font-size: 1.2rem;
  font-weight: 600;
  color: #111827;
  margin: 0 0 0.4rem;
}

.ended-sub {
  color: #6b7280;
  font-size: 0.9rem;
  margin: 0 0 1.5rem;
}

.view-report-link {
  color: #4f46e5;
  text-decoration: none;
  font-size: 0.9rem;
  font-weight: 500;
}
.view-report-link:hover { text-decoration: underline; }

/* Error / empty */
.error-message {
  background: #fef2f2;
  border: 1px solid #fecaca;
  color: #b91c1c;
  border-radius: 6px;
  padding: 0.6rem 0.8rem;
  font-size: 0.875rem;
  display: flex;
  align-items: center;
  gap: 0.75rem;
}

.retry-link {
  background: none;
  border: 1px solid #b91c1c;
  color: #b91c1c;
  padding: 0.2rem 0.6rem;
  border-radius: 4px;
  font-size: 0.8rem;
  cursor: pointer;
}
.retry-link:hover { background: #fecaca; }

.empty-state {
  text-align: center;
  color: #9ca3af;
  font-size: 0.9rem;
  padding: 2rem;
}
</style>
