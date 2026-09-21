<template>
  <div class="page">
    <header class="page-header">
      <div class="header-content">
        <div>
          <div class="header-top">
            <router-link
              v-if="report"
              :to="{ name: 'course-detail', params: { courseId: report.session.courseId }, query: { name: report.session.courseName, code: report.session.courseCode } }"
              class="back-link"
            >← Back to Course</router-link>
            <router-link v-else :to="{ name: 'lecturer-dashboard' }" class="back-link">← My Courses</router-link>
          </div>
          <h1>{{ report ? formatDate(report.session.classDate) : 'Session' }}</h1>
          <p class="subtitle">
            <span v-if="report" class="header-code-badge">{{ report.session.courseCode }}</span>
            <span v-if="report" class="header-status"> — {{ report.session.status === 'OPEN' ? 'Open' : 'Closed' }}</span>
          </p>
        </div>
        <button class="logout-button" @click="logout">Sign out</button>
      </div>
    </header>

    <main class="page-main">
      <div v-if="loading" class="center-message">Loading report…</div>

      <div v-else-if="loadError" class="error-message" role="alert">
        Could not load session report.
        <button class="retry-link" @click="loadReport">Try again</button>
      </div>

      <template v-else-if="report">
        <!-- Session info card -->
        <div class="info-card">
          <div class="info-row">
            <span class="info-label">Course</span>
            <span class="info-value">{{ report.session.courseName }}</span>
          </div>
          <div class="info-row">
            <span class="info-label">Date</span>
            <span class="info-value">{{ formatDate(report.session.classDate) }}</span>
          </div>
          <div class="info-row">
            <span class="info-label">Status</span>
            <span class="badge" :class="report.session.status === 'OPEN' ? 'badge-green' : 'badge-grey'">
              {{ report.session.status === 'OPEN' ? 'Open' : 'Closed' }}
            </span>
          </div>
          <div class="info-row">
            <span class="info-label">Attendance</span>
            <span class="info-value">
              <strong>{{ report.present.length }}</strong> present,
              <strong>{{ report.absent.length }}</strong> absent
              ({{ report.present.length + report.absent.length }} enrolled)
            </span>
          </div>
        </div>

        <!-- Toolbar: export button -->
        <div class="toolbar">
          <button
            class="export-button"
            :disabled="exporting"
            @click="exportCsv"
          >
            <span v-if="exporting">Exporting…</span>
            <span v-else>Export CSV</span>
          </button>
          <span v-if="exportError" class="export-error">{{ exportError }}</span>
        </div>

        <!-- Roster: two columns -->
        <div class="roster-grid">
          <!-- Present column -->
          <section class="roster-card">
            <div class="roster-header roster-header-present">
              <h2>Present</h2>
              <span class="count-badge count-badge-present">{{ report.present.length }}</span>
            </div>

            <div v-if="report.present.length === 0" class="empty-state">
              No students checked in yet.
            </div>

            <ul v-else class="student-list">
              <li v-for="record in report.present" :key="record.studentId" class="student-row">
                <div class="student-info">
                  <span class="student-name">{{ record.name }}</span>
                  <span class="student-number">{{ record.studentNumber }}</span>
                </div>
                <div class="student-meta">
                  <span class="badge" :class="record.method === 'FACE_SCAN' ? 'badge-green' : 'badge-grey'">
                    {{ record.method === 'FACE_SCAN' ? 'Face scan' : 'Manual' }}
                  </span>
                  <span class="checkin-time">{{ formatTime(record.checkInTime) }}</span>
                  <button
                    class="action-button action-button-remove"
                    :disabled="pendingStudents.has(record.studentId)"
                    @click="markAbsent(record.studentId)"
                  >
                    <span v-if="pendingStudents.has(record.studentId)">…</span>
                    <span v-else>Remove</span>
                  </button>
                </div>
              </li>
            </ul>
          </section>

          <!-- Absent column -->
          <section class="roster-card">
            <div class="roster-header roster-header-absent">
              <h2>Absent</h2>
              <span class="count-badge count-badge-absent">{{ report.absent.length }}</span>
            </div>

            <div v-if="report.absent.length === 0" class="empty-state">
              All students are present.
            </div>

            <ul v-else class="student-list">
              <li v-for="student in report.absent" :key="student.studentId" class="student-row">
                <div class="student-info">
                  <span class="student-name">{{ student.name }}</span>
                  <span class="student-number">{{ student.studentNumber }}</span>
                </div>
                <button
                  class="action-button action-button-add"
                  :disabled="pendingStudents.has(student.studentId)"
                  @click="markPresent(student.studentId)"
                >
                  <span v-if="pendingStudents.has(student.studentId)">…</span>
                  <span v-else>Mark Present</span>
                </button>
              </li>
            </ul>
          </section>
        </div>

        <div v-if="overrideError" class="override-error" role="alert">{{ overrideError }}</div>
      </template>
    </main>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '../../stores/auth.js'
import api from '../../services/api.js'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

const sessionId = route.params.sessionId

const report = ref(null)
const loading = ref(true)
const loadError = ref(false)

// Track which student IDs have an in-flight override request
const pendingStudents = reactive(new Set())

const exporting = ref(false)
const exportError = ref('')
const overrideError = ref('')

async function loadReport() {
  loading.value = true
  loadError.value = false
  try {
    const { data } = await api.get(`/lecturer/sessions/${sessionId}/report`)
    report.value = data
  } catch {
    loadError.value = true
  } finally {
    loading.value = false
  }
}

async function markPresent(studentId) {
  await override(studentId, 'MARK_PRESENT')
}

async function markAbsent(studentId) {
  await override(studentId, 'MARK_ABSENT')
}

async function override(studentId, action) {
  overrideError.value = ''
  pendingStudents.add(studentId)
  try {
    const { data } = await api.post(`/lecturer/sessions/${sessionId}/override`, { studentId, action })
    report.value = data
  } catch {
    overrideError.value = 'Override failed. Please try again.'
  } finally {
    pendingStudents.delete(studentId)
  }
}

async function exportCsv() {
  exporting.value = true
  exportError.value = ''
  try {
    const response = await api.get(`/lecturer/sessions/${sessionId}/export`, {
      params: { format: 'csv' },
      responseType: 'blob',
    })
    const url = URL.createObjectURL(response.data)
    const anchor = document.createElement('a')
    const disposition = response.headers['content-disposition'] ?? ''
    const match = disposition.match(/filename="?([^";\n]+)"?/)
    anchor.href = url
    anchor.download = match ? match[1] : `attendance-session-${sessionId}.csv`
    document.body.appendChild(anchor)
    anchor.click()
    document.body.removeChild(anchor)
    URL.revokeObjectURL(url)
  } catch {
    exportError.value = 'Export failed. Please try again.'
  } finally {
    exporting.value = false
  }
}

function formatDate(dateStr) {
  const date = new Date(dateStr + 'T00:00:00')
  return date.toLocaleDateString('en-US', { year: 'numeric', month: 'short', day: 'numeric' })
}

function formatTime(dateTimeStr) {
  if (!dateTimeStr) return '—'
  return new Date(dateTimeStr).toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit' })
}

function logout() {
  authStore.clearAuth()
  router.push({ name: 'login' })
}

onMounted(loadReport)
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
  margin: 0 0 0.2rem;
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

.header-status { color: rgba(255, 255, 255, 0.85); }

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

/* Info card */
.info-card {
  background: #fff;
  border-radius: 10px;
  box-shadow: 0 1px 6px rgba(0, 0, 0, 0.07);
  padding: 1.5rem 1.75rem;
  margin-bottom: 1rem;
  display: flex;
  flex-direction: column;
  gap: 0.75rem;
}

.info-row {
  display: flex;
  align-items: center;
  gap: 1rem;
}

.info-label {
  font-size: 0.78rem;
  font-weight: 600;
  color: #6b7280;
  text-transform: uppercase;
  letter-spacing: 0.04em;
  width: 90px;
  flex-shrink: 0;
}

.info-value {
  font-size: 0.9rem;
  color: #111827;
}

/* Toolbar */
.toolbar {
  display: flex;
  align-items: center;
  gap: 0.75rem;
  margin-bottom: 1.25rem;
}

.export-button {
  padding: 0.45rem 1rem;
  background: #fff;
  border: 1px solid #d1d5db;
  color: #374151;
  border-radius: 6px;
  font-size: 0.875rem;
  font-weight: 500;
  cursor: pointer;
  transition: background 0.15s, border-color 0.15s;
}
.export-button:hover:not(:disabled) { background: #f9fafb; border-color: #9ca3af; }
.export-button:disabled { opacity: 0.6; cursor: not-allowed; }

.export-error {
  font-size: 0.85rem;
  color: #b91c1c;
}

/* Roster grid */
.roster-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 1.25rem;
  align-items: start;
}

@media (max-width: 680px) {
  .roster-grid { grid-template-columns: 1fr; }
}

.roster-card {
  background: #fff;
  border-radius: 10px;
  box-shadow: 0 1px 6px rgba(0, 0, 0, 0.07);
  overflow: hidden;
}

.roster-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 1rem 1.25rem;
  border-bottom: 1px solid #f3f4f6;
}

.roster-header h2 {
  font-size: 0.95rem;
  font-weight: 600;
  margin: 0;
}

.roster-header-present { background: #f0fdf4; }
.roster-header-present h2 { color: #15803d; }

.roster-header-absent { background: #f9fafb; }
.roster-header-absent h2 { color: #374151; }

.count-badge {
  font-size: 0.78rem;
  font-weight: 600;
  padding: 0.15rem 0.55rem;
  border-radius: 999px;
}

.count-badge-present { background: #dcfce7; color: #15803d; }
.count-badge-absent  { background: #e5e7eb; color: #6b7280; }

/* Student list */
.student-list {
  list-style: none;
  margin: 0;
  padding: 0;
}

.student-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0.7rem 1.25rem;
  border-bottom: 1px solid #f3f4f6;
  gap: 0.5rem;
}
.student-row:last-child { border-bottom: none; }

.student-info {
  display: flex;
  flex-direction: column;
  gap: 0.1rem;
  min-width: 0;
}

.student-name {
  font-size: 0.875rem;
  font-weight: 500;
  color: #111827;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.student-number {
  font-size: 0.75rem;
  color: #9ca3af;
}

.student-meta {
  display: flex;
  align-items: center;
  gap: 0.4rem;
  flex-shrink: 0;
}

.checkin-time {
  font-size: 0.75rem;
  color: #9ca3af;
  white-space: nowrap;
}

/* Action buttons */
.action-button {
  padding: 0.25rem 0.65rem;
  border-radius: 5px;
  font-size: 0.78rem;
  font-weight: 500;
  cursor: pointer;
  transition: background 0.15s;
  white-space: nowrap;
  min-width: 56px;
  text-align: center;
}

.action-button:disabled { opacity: 0.5; cursor: not-allowed; }

.action-button-remove {
  background: #fef2f2;
  border: 1px solid #fecaca;
  color: #b91c1c;
}
.action-button-remove:hover:not(:disabled) { background: #fee2e2; }

.action-button-add {
  background: #f0fdf4;
  border: 1px solid #bbf7d0;
  color: #15803d;
}
.action-button-add:hover:not(:disabled) { background: #dcfce7; }

/* Badges */
.badge {
  display: inline-block;
  padding: 0.15rem 0.5rem;
  border-radius: 999px;
  font-size: 0.72rem;
  font-weight: 600;
}
.badge-green { background: #dcfce7; color: #15803d; }
.badge-grey  { background: #f3f4f6; color: #6b7280; }

/* Empty state */
.empty-state {
  text-align: center;
  color: #9ca3af;
  font-size: 0.875rem;
  padding: 2rem 1.25rem;
}

/* Error */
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

.override-error {
  margin-top: 1rem;
  background: #fef2f2;
  border: 1px solid #fecaca;
  color: #b91c1c;
  border-radius: 6px;
  padding: 0.5rem 0.8rem;
  font-size: 0.85rem;
}
</style>
