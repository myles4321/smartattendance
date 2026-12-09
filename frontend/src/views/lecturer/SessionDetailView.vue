<template>
  <div class="page-content">
    <router-link
      v-if="report"
      :to="{ name: 'course-detail', params: { courseId: report.session.courseId }, query: { name: report.session.courseName, code: report.session.courseCode } }"
      class="page-back"
    >
      <ChevronLeft :size="16" />
      {{ report.session.courseName || 'Course' }}
    </router-link>
    <router-link v-else :to="{ name: 'lecturer-dashboard' }" class="page-back">
      <ChevronLeft :size="16" />
      My Courses
    </router-link>

    <div class="page-hdr">
      <div>
        <div style="display: flex; align-items: center; gap: 0.625rem; flex-wrap: wrap; margin-bottom: 0.25rem;">
          <h1 class="page-title">
            {{ report ? formatDate(report.session.classDate) : 'Session Report' }}
          </h1>
          <span v-if="report" class="badge" :class="report.session.status === 'OPEN' ? 'badge-success' : 'badge-neutral'">
            {{ report.session.status === 'OPEN' ? 'Open' : 'Closed' }}
          </span>
        </div>
        <p v-if="report" class="page-subtitle">
          {{ report.session.courseName }} · {{ report.present.length }} present, {{ report.absent.length }} absent
        </p>
      </div>
      <div v-if="report" style="display: flex; gap: 0.5rem;">
        <button class="btn btn-secondary" :disabled="exporting !== ''" @click="exportReport('csv')">
          <span v-if="exporting === 'csv'" class="spinner spinner-muted" aria-hidden="true"></span>
          <Download v-else :size="15" />
          {{ exporting === 'csv' ? 'Exporting…' : 'CSV' }}
        </button>
        <button class="btn btn-secondary" :disabled="exporting !== ''" @click="exportReport('pdf')">
          <span v-if="exporting === 'pdf'" class="spinner spinner-muted" aria-hidden="true"></span>
          <Download v-else :size="15" />
          {{ exporting === 'pdf' ? 'Exporting…' : 'PDF' }}
        </button>
      </div>
    </div>

    <div v-if="loading" style="display: flex; flex-direction: column; gap: 0.75rem;">
      <div class="skeleton" style="height: 300px; border-radius: var(--radius-lg);" />
    </div>

    <div v-else-if="loadError" class="alert alert-error">
      Could not load session report.
      <button class="btn btn-sm btn-danger-soft" style="margin-left: auto;" @click="loadReport">Retry</button>
    </div>

    <template v-else-if="report">
      <div v-if="exportError" class="alert alert-error" style="margin-bottom: 1rem;">{{ exportError }}</div>
      <div v-if="overrideError" class="alert alert-error" style="margin-bottom: 1rem;">{{ overrideError }}</div>

      <div class="grid-2">
        <section class="card">
          <div class="roster-header present-header">
            <div style="display: flex; align-items: center; gap: 0.5rem;">
              <CheckCircle2 :size="16" />
              <h2 class="card-title">Present</h2>
            </div>
            <span class="badge badge-success">{{ report.present.length }}</span>
          </div>

          <div v-if="report.present.length === 0" class="empty-state" style="padding: 2rem;">
            <p class="empty-state-title" style="margin: 0;">No students checked in</p>
          </div>

          <ul v-else class="roster-list">
            <li v-for="record in report.present" :key="record.studentId" class="roster-row">
              <div class="roster-info">
                <span class="roster-name">{{ record.name }}</span>
                <span class="roster-id">{{ record.studentNumber }}</span>
              </div>
              <div class="roster-meta">
                <span class="badge" :class="record.method === 'FACE_SCAN' ? 'badge-success' : 'badge-info'">
                  {{ record.method === 'FACE_SCAN' ? 'Face' : 'Manual' }}
                </span>
                <span class="roster-time">{{ formatTime(record.checkInTime) }}</span>
                <button
                  class="btn btn-sm btn-danger-soft"
                  :disabled="pendingStudents.has(record.studentId)"
                  @click="markAbsent(record.studentId)"
                >
                  {{ pendingStudents.has(record.studentId) ? '…' : 'Remove' }}
                </button>
              </div>
            </li>
          </ul>
        </section>

        <section class="card">
          <div class="roster-header absent-header">
            <div style="display: flex; align-items: center; gap: 0.5rem;">
              <XCircle :size="16" />
              <h2 class="card-title">Absent</h2>
            </div>
            <span class="badge badge-neutral">{{ report.absent.length }}</span>
          </div>

          <div v-if="report.absent.length === 0" class="empty-state" style="padding: 2rem;">
            <p class="empty-state-title" style="margin: 0;">All students are present</p>
          </div>

          <ul v-else class="roster-list">
            <li v-for="student in report.absent" :key="student.studentId" class="roster-row">
              <div class="roster-info">
                <span class="roster-name">{{ student.name }}</span>
                <span class="roster-id">{{ student.studentNumber }}</span>
              </div>
              <button
                class="btn btn-sm btn-success-soft"
                :disabled="pendingStudents.has(student.studentId)"
                @click="markPresent(student.studentId)"
              >
                {{ pendingStudents.has(student.studentId) ? '…' : 'Mark Present' }}
              </button>
            </li>
          </ul>
        </section>
      </div>
    </template>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import api from '../../services/api.js'
import { ChevronLeft, CheckCircle2, XCircle, Download } from 'lucide-vue-next'

const route     = useRoute()
const sessionId = route.params.sessionId

const report    = ref(null)
const loading   = ref(true)
const loadError = ref(false)

const pendingStudents = reactive(new Set())

const exporting   = ref('')   // 'csv' | 'pdf' | ''
const exportError = ref('')
const overrideError = ref('')

async function loadReport() {
  loading.value   = true
  loadError.value = false
  try {
    const { data } = await api.get(`/lecturer/sessions/${sessionId}/report`)
    report.value = data
  } catch { loadError.value = true }
  finally  { loading.value = false }
}

async function markPresent(studentId) { await override(studentId, 'MARK_PRESENT') }
async function markAbsent(studentId)  { await override(studentId, 'MARK_ABSENT')  }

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

async function exportReport(format) {
  exporting.value   = format
  exportError.value = ''
  try {
    const response = await api.get(`/lecturer/sessions/${sessionId}/export`, {
      params: { format },
      responseType: 'blob',
    })
    const url    = URL.createObjectURL(response.data)
    const anchor = document.createElement('a')
    const disp   = response.headers['content-disposition'] ?? ''
    const match  = disp.match(/filename="?([^";\n]+)"?/)
    anchor.href     = url
    anchor.download = match ? match[1] : `attendance-session-${sessionId}.${format}`
    document.body.appendChild(anchor)
    anchor.click()
    document.body.removeChild(anchor)
    setTimeout(() => URL.revokeObjectURL(url), 150)
  } catch {
    exportError.value = 'Export failed. Please try again.'
  } finally {
    exporting.value = ''
  }
}

function formatDate(dateStr) {
  return new Date(dateStr + 'T00:00:00').toLocaleDateString('en-US', { year: 'numeric', month: 'short', day: 'numeric' })
}

function formatTime(dateTimeStr) {
  if (!dateTimeStr) return '-'
  return new Date(dateTimeStr).toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit' })
}

onMounted(loadReport)
</script>

<style scoped>
.roster-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0.875rem 1.25rem;
  border-bottom: 1px solid var(--border);
}

.present-header { background: var(--success-bg); color: var(--success); }
.absent-header  { background: #f8fafc; color: var(--text-secondary); }

.roster-list { list-style: none; margin: 0; padding: 0; }

.roster-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
  padding: 0.625rem 1.25rem;
  border-bottom: 1px solid var(--border);
  transition: background 0.15s;
}
.roster-row:last-child { border-bottom: none; }
.roster-row:hover { background: #f8fafc; }

.roster-info { display: flex; flex-direction: column; gap: 0.0625rem; min-width: 0; }
.roster-name { font-size: var(--text-sm); font-weight: 500; color: var(--text); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.roster-id   { font-size: var(--text-xs); color: var(--text-muted); }

.roster-meta { display: flex; align-items: center; gap: 0.375rem; flex-shrink: 0; }
.roster-time { font-size: var(--text-xs); color: var(--text-muted); white-space: nowrap; }
</style>
