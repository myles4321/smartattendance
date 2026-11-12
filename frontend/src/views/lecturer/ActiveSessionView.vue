<template>
  <div class="page-content">
    <!-- Breadcrumb -->
    <router-link
      v-if="session"
      :to="{ name: 'course-detail', params: { courseId: session.courseId }, query: { name: session.courseName, code: session.courseCode } }"
      class="page-back"
    >
      <ChevronLeft :size="16" />
      {{ session.courseName || 'Course' }}
    </router-link>
    <router-link v-else :to="{ name: 'lecturer-dashboard' }" class="page-back">
      <ChevronLeft :size="16" />
      My Courses
    </router-link>

    <div class="page-hdr" style="margin-bottom: 1.25rem;">
      <div>
        <div style="display: flex; align-items: center; gap: 0.5rem; margin-bottom: 0.25rem;">
          <h1 class="page-title">Active Session</h1>
          <span v-if="session" class="badge badge-success">Live</span>
        </div>
        <p v-if="session" class="page-subtitle">
          {{ session.courseCode }} — {{ formatDate(session.classDate) }}
        </p>
      </div>
    </div>

    <div v-if="loading" style="display: flex; flex-direction: column; gap: 0.75rem;">
      <div class="skeleton" style="height: 400px; border-radius: var(--radius-lg);" />
    </div>

    <div v-else-if="loadError" class="alert alert-error">
      Could not load session.
      <button class="btn btn-sm btn-danger-soft" style="margin-left: auto;" @click="loadSession">Retry</button>
    </div>

    <div v-else-if="sessionEnded" class="card card-padded" style="text-align: center; padding: 3rem;">
      <div class="ended-icon">
        <CheckCircle2 :size="28" color="var(--success)" />
      </div>
      <h2 style="font-size: var(--text-xl); font-weight: 700; color: var(--text); margin: 0 0 0.375rem; letter-spacing: -0.01em;">Session Ended</h2>
      <p style="font-size: var(--text-sm); color: var(--text-secondary); margin: 0 0 1.5rem;">
        {{ presentCount }} student{{ presentCount !== 1 ? 's' : '' }} checked in
      </p>
      <router-link :to="{ name: 'session-detail', params: { sessionId } }" class="btn btn-primary">
        View Full Report
        <ArrowRight :size="15" />
      </router-link>
    </div>

    <div v-else-if="session" class="grid-session">
      <section class="card">
        <div class="card-header">
          <h2 class="card-title">QR Code</h2>
          <span
            class="badge"
            :class="secondsLeft <= 0 ? 'badge-error' : secondsLeft <= 60 ? 'badge-warning' : 'badge-primary'"
          >
            <Timer :size="10" />
            <span v-if="secondsLeft > 0">{{ countdownDisplay }}</span>
            <span v-else>Expired</span>
          </span>
        </div>

        <div class="card-body">
          <div class="qr-area">
            <img v-if="qrObjectUrl" :src="qrObjectUrl" alt="Session QR Code" class="qr-image" />
            <div v-else-if="qrLoading" class="qr-placeholder skeleton" />
            <div v-else class="qr-placeholder qr-error">
              <AlertCircle :size="24" />
              <span>Failed to load QR</span>
            </div>
          </div>

          <p class="qr-hint">Students scan this QR code to access the check-in page. It expires 15 minutes after creation.</p>

          <button
            class="btn btn-danger-soft btn-full"
            style="margin-top: 0.25rem;"
            :disabled="closing"
            @click="closeSession"
          >
            <span v-if="closing" class="spinner spinner-muted" aria-hidden="true"></span>
            <XCircle v-else :size="15" />
            {{ closing ? 'Closing…' : 'Close Session' }}
          </button>

          <div v-if="closeError" class="alert alert-error" style="margin-top: 0.75rem;">{{ closeError }}</div>
        </div>
      </section>

      <section class="card">
        <div class="card-header">
          <h2 class="card-title">Checked In</h2>
          <span class="badge badge-neutral">{{ presentCount }} present</span>
        </div>

        <div v-if="present.length === 0" class="empty-state" style="padding: 2rem 1.5rem;">
          <Users :size="28" class="empty-state-icon" />
          <p class="empty-state-title">Waiting for check-ins</p>
          <p class="empty-state-body" style="margin-bottom: 0;">Share the QR code with your students.</p>
        </div>

        <ul v-else class="attendee-list">
          <li v-for="record in present" :key="record.studentId" class="attendee-row">
            <div class="attendee-avatar">{{ record.name.charAt(0) }}</div>
            <div class="attendee-info">
              <span class="attendee-name">{{ record.name }}</span>
              <span class="attendee-time">{{ formatTime(record.checkInTime) }}</span>
            </div>
            <span class="badge" :class="record.method === 'FACE_SCAN' ? 'badge-success' : 'badge-info'">
              {{ record.method === 'FACE_SCAN' ? 'Face' : 'Manual' }}
            </span>
          </li>
        </ul>
      </section>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import api from '../../services/api.js'
import { ChevronLeft, CheckCircle2, ArrowRight, Timer, AlertCircle, XCircle, Users } from 'lucide-vue-next'

const route  = useRoute()
const router = useRouter()

const sessionId = route.params.sessionId

const session   = ref(null)
const loading   = ref(true)
const loadError = ref(false)

const qrObjectUrl = ref(null)
const qrLoading   = ref(true)

const present      = ref([])
const sessionEnded = ref(false)

const closing    = ref(false)
const closeError = ref('')

const secondsLeft = ref(0)
let countdownTimer = null
let pollTimer      = null

const presentCount = computed(() => present.value.length)

const countdownDisplay = computed(() => {
  const m = Math.floor(secondsLeft.value / 60).toString().padStart(2, '0')
  const s = (secondsLeft.value % 60).toString().padStart(2, '0')
  return `${m}:${s}`
})

async function loadSession() {
  loading.value   = true
  loadError.value = false
  try {
    const { data } = await api.get(`/lecturer/sessions/${sessionId}`)
    session.value = data
    if (data.status === 'CLOSED') {
      sessionEnded.value = true
      await fetchReport()
      return
    }
    startCountdown(data.expiresAt)
    loadQrCode()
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
      fetchReport().then(() => { sessionEnded.value = true })
    }
  }
  tick()
  countdownTimer = setInterval(tick, 1000)
}

async function loadQrCode() {
  qrLoading.value = true
  try {
    const response = await api.get(`/lecturer/sessions/${sessionId}/qr`, { responseType: 'blob' })
    if (qrObjectUrl.value) URL.revokeObjectURL(qrObjectUrl.value)
    qrObjectUrl.value = URL.createObjectURL(response.data)
  } catch { /* qrObjectUrl stays null */ }
  finally { qrLoading.value = false }
}

async function fetchReport() {
  try {
    const { data } = await api.get(`/lecturer/sessions/${sessionId}/report`)
    present.value = data.present
    if (data.session.status === 'CLOSED') { stopTimers(); sessionEnded.value = true }
  } catch { /* silently ignore polling errors */ }
}

function startPolling() { pollTimer = setInterval(fetchReport, 5000) }

function stopTimers() {
  if (countdownTimer) { clearInterval(countdownTimer); countdownTimer = null }
  if (pollTimer)      { clearInterval(pollTimer);      pollTimer      = null }
}

async function closeSession() {
  closing.value    = true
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
  return new Date(dateStr + 'T00:00:00').toLocaleDateString('en-US', { year: 'numeric', month: 'short', day: 'numeric' })
}

function formatTime(dateTimeStr) {
  return new Date(dateTimeStr).toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit' })
}

onMounted(loadSession)
onUnmounted(() => {
  stopTimers()
  if (qrObjectUrl.value) URL.revokeObjectURL(qrObjectUrl.value)
})
</script>

<style scoped>
.ended-icon {
  width: 56px;
  height: 56px;
  background: var(--success-bg);
  border: 1px solid var(--success-border);
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  margin: 0 auto 1rem;
}

.qr-area {
  display: flex;
  justify-content: center;
  margin-bottom: 1rem;
}

.qr-image {
  width: 240px;
  height: 240px;
  border: 1px solid var(--border);
  border-radius: var(--radius);
}

.qr-placeholder {
  width: 240px;
  height: 240px;
  border-radius: var(--radius);
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 0.5rem;
  color: var(--text-muted);
  background: var(--bg);
  font-size: var(--text-sm);
}

.qr-error { background: var(--error-bg); color: var(--error-text); }

.qr-hint {
  font-size: var(--text-xs);
  color: var(--text-secondary);
  text-align: center;
  line-height: 1.6;
  margin-bottom: 1rem;
}

/* Attendee list */
.attendee-list {
  list-style: none;
  margin: 0;
  padding: 0;
}

.attendee-row {
  display: flex;
  align-items: center;
  gap: 0.75rem;
  padding: 0.6875rem 1.5rem;
  border-bottom: 1px solid var(--border);
  transition: background 0.15s;
}
.attendee-row:last-child { border-bottom: none; }
.attendee-row:hover { background: #f8fafc; }

.attendee-avatar {
  width: 28px;
  height: 28px;
  background: var(--primary-surface);
  color: var(--primary);
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 0.75rem;
  font-weight: 700;
  flex-shrink: 0;
}

.attendee-info { flex: 1; min-width: 0; }
.attendee-name { font-size: var(--text-sm); font-weight: 500; color: var(--text); display: block; }
.attendee-time { font-size: var(--text-xs); color: var(--text-muted); }
</style>
