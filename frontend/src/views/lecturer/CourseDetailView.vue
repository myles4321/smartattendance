<template>
  <div class="page-content">
    <router-link :to="{ name: 'lecturer-dashboard' }" class="page-back">
      <ChevronLeft :size="16" />
      My Courses
    </router-link>

    <div class="page-hdr">
      <div>
        <div style="display: flex; align-items: center; gap: 0.625rem; margin-bottom: 0.25rem;">
          <h1 class="page-title">{{ courseName || 'Course' }}</h1>
          <span class="badge badge-primary">{{ courseCode }}</span>
        </div>
        <p class="page-subtitle">Manage students and attendance sessions</p>
      </div>
    </div>

    <div class="tabs" style="margin-bottom: 1.25rem;">
      <button class="tab" :class="{ active: activeTab === 'students' }" @click="activeTab = 'students'">
        Students
        <span v-if="!studentsLoading && !studentsError" class="tab-count">{{ students.length }}</span>
      </button>
      <button class="tab" :class="{ active: activeTab === 'sessions' }" @click="activeTab = 'sessions'">
        Sessions
        <span v-if="!sessionsLoading && !sessionsError" class="tab-count">{{ sessions.length }}</span>
      </button>
      <button class="tab" :class="{ active: activeTab === 'analytics' }" @click="switchToAnalytics">
        Analytics
      </button>
    </div>

    <div v-if="activeTab === 'students'" class="card">
      <div v-if="studentsLoading" style="padding: 1.5rem; display: flex; flex-direction: column; gap: 0.75rem;">
        <div v-for="n in 5" :key="n" class="skeleton" style="height: 44px;" />
      </div>

      <div v-else-if="studentsError" class="card-body">
        <div class="alert alert-error">
          Could not load students.
          <button class="btn btn-sm btn-danger-soft" style="margin-left: auto;" @click="fetchStudents">Retry</button>
        </div>
      </div>

      <div v-else-if="students.length === 0" class="empty-state">
        <Users :size="32" class="empty-state-icon" />
        <p class="empty-state-title">No students enrolled</p>
        <p class="empty-state-body">No students have been enrolled in this course yet.</p>
      </div>

      <div v-else class="table-wrap">
        <table class="data-table">
          <thead>
            <tr>
              <th>Name</th>
              <th>Student ID</th>
              <th>Email</th>
              <th>Face Profile</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="student in students" :key="student.id">
              <td style="font-weight: 500;">{{ student.name }}</td>
              <td class="mono">{{ student.studentId }}</td>
              <td style="color: var(--text-secondary);">{{ student.email }}</td>
              <td>
                <span class="badge" :class="student.hasFaceProfile ? 'badge-success' : 'badge-neutral'">
                  {{ student.hasFaceProfile ? 'Enrolled' : 'Not enrolled' }}
                </span>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <div v-if="activeTab === 'sessions'" class="card">
      <div class="card-header">
        <div>
          <h2 class="card-title">Attendance Sessions</h2>
        </div>
        <button class="btn btn-primary btn-sm" @click="showModal = true">
          <Plus :size="14" />
          New Session
        </button>
      </div>

      <div v-if="sessionsLoading" style="padding: 1.5rem; display: flex; flex-direction: column; gap: 0.75rem;">
        <div v-for="n in 3" :key="n" class="skeleton" style="height: 44px;" />
      </div>

      <div v-else-if="sessionsError" class="card-body">
        <div class="alert alert-error">
          Could not load sessions.
          <button class="btn btn-sm btn-danger-soft" style="margin-left: auto;" @click="fetchSessions">Retry</button>
        </div>
      </div>

      <div v-else-if="sessions.length === 0" class="empty-state">
        <CalendarDays :size="32" class="empty-state-icon" />
        <p class="empty-state-title">No sessions yet</p>
        <p class="empty-state-body">Start a new session to begin taking attendance.</p>
        <button class="btn btn-primary" @click="showModal = true">
          <Plus :size="15" />
          Start First Session
        </button>
      </div>

      <div v-else class="table-wrap">
        <table class="data-table clickable" @click.stop>
          <thead>
            <tr>
              <th>Date</th>
              <th>Attendance</th>
              <th>Status</th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="session in sessions"
              :key="session.id"
              style="cursor: pointer;"
              @click="navigateToSession(session)"
            >
              <td style="font-weight: 500;">{{ formatDate(session.classDate) }}</td>
              <td>
                <span style="font-size: var(--text-sm);">
                  <strong>{{ session.presentCount }}</strong>
                  <span style="color: var(--text-secondary);"> / {{ session.totalEnrolled }} present</span>
                </span>
              </td>
              <td>
                <span class="badge" :class="session.status === 'OPEN' ? 'badge-success' : 'badge-neutral'">
                  {{ session.status === 'OPEN' ? 'Open' : 'Closed' }}
                </span>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>
  </div>

  <div v-if="activeTab === 'analytics'" class="card">
    <div class="card-header">
      <h2 class="card-title">Semester Analytics</h2>
      <span v-if="analyticsData.length > 0" style="font-size: var(--text-sm); color: var(--text-secondary);">
        {{ lowAttendanceCount }} student{{ lowAttendanceCount !== 1 ? 's' : '' }} below 70%
      </span>
    </div>

    <div v-if="analyticsLoading" style="padding: 1.5rem; display: flex; flex-direction: column; gap: 0.75rem;">
      <div v-for="n in 5" :key="n" class="skeleton" style="height: 44px;" />
    </div>

    <div v-else-if="analyticsError" class="card-body">
      <div class="alert alert-error">
        Could not load analytics.
        <button class="btn btn-sm btn-danger-soft" style="margin-left: auto;" @click="fetchAnalytics">Retry</button>
      </div>
    </div>

    <div v-else-if="analyticsData.length === 0" class="empty-state">
      <BarChart2 :size="32" class="empty-state-icon" />
      <p class="empty-state-title">No data yet</p>
      <p class="empty-state-body">Start sessions and have students check in to see analytics.</p>
    </div>

    <div v-else>
      <div style="padding: 1.25rem 1.5rem;">
        <canvas ref="chartCanvas" style="max-height: 280px;"></canvas>
      </div>

      <div class="table-wrap">
        <table class="data-table">
          <thead>
            <tr>
              <th>Student</th>
              <th>Student ID</th>
              <th>Attended</th>
              <th>Total Sessions</th>
              <th>Rate</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in analyticsData" :key="row.studentId" :class="{ 'row-low-attendance': row.lowAttendance }">
              <td style="font-weight: 500;">
                {{ row.studentName }}
                <span v-if="row.lowAttendance" class="badge badge-warning" style="margin-left: 0.5rem; font-size: 0.6rem;">Low</span>
              </td>
              <td class="mono">{{ row.studentNumber }}</td>
              <td>{{ row.sessionsAttended }}</td>
              <td style="color: var(--text-secondary);">{{ row.totalSessions }}</td>
              <td>
                <div style="display: flex; align-items: center; gap: 0.625rem;">
                  <div class="rate-bar-track">
                    <div
                      class="rate-bar-fill"
                      :class="row.lowAttendance ? 'rate-bar-low' : 'rate-bar-ok'"
                      :style="{ width: row.attendanceRate + '%' }"
                    ></div>
                  </div>
                  <span style="font-size: var(--text-sm); font-weight: 600; min-width: 42px;">
                    {{ row.attendanceRate }}%
                  </span>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>
  </div>

  <div v-if="showModal" class="modal-overlay" @click.self="closeModal">
    <div class="modal" role="dialog" aria-modal="true" aria-labelledby="session-modal-title">
      <div class="modal-header">
        <h2 class="modal-title" id="session-modal-title">Start New Session</h2>
        <button class="btn btn-icon btn-ghost" @click="closeModal" aria-label="Close"><X :size="18" /></button>
      </div>
      <div class="modal-body">
        <div class="form-field">
          <label class="form-label" for="classDate">Class date</label>
          <input
            id="classDate"
            v-model="modalDate"
            class="form-input"
            type="date"
            :max="maxDate"
          />
        </div>
        <div v-if="modalError" class="alert alert-error" style="margin-top: 0.875rem;">{{ modalError }}</div>
      </div>
      <div class="modal-footer">
        <button class="btn btn-secondary" @click="closeModal">Cancel</button>
        <button class="btn btn-primary" :disabled="modalSubmitting || !modalDate" @click="submitSession">
          <span v-if="modalSubmitting" class="spinner" aria-hidden="true"></span>
          <span>{{ modalSubmitting ? 'Starting…' : 'Start Session' }}</span>
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, nextTick } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import api from '../../services/api.js'
import { ChevronLeft, Users, CalendarDays, Plus, X, BarChart2 } from 'lucide-vue-next'
import { Chart, BarController, BarElement, CategoryScale, LinearScale, Tooltip, Legend } from 'chart.js'

Chart.register(BarController, BarElement, CategoryScale, LinearScale, Tooltip, Legend)

const route  = useRoute()
const router = useRouter()

const courseId  = route.params.courseId
const courseName = ref(route.query.name || '')
const courseCode = ref(route.query.code || '')
const activeTab  = ref('students')

const students        = ref([])
const studentsLoading = ref(true)
const studentsError   = ref(false)

const sessions        = ref([])
const sessionsLoading = ref(true)
const sessionsError   = ref(false)

const showModal       = ref(false)
const modalDate       = ref(todayIso())
const modalSubmitting = ref(false)
const modalError      = ref('')

const analyticsData    = ref([])
const analyticsLoading = ref(false)
const analyticsError   = ref(false)
const chartCanvas      = ref(null)
let chartInstance      = null

const lowAttendanceCount = computed(() => analyticsData.value.filter(r => r.lowAttendance).length)

const maxDate = computed(() => todayIso())

function todayIso() { return new Date().toISOString().slice(0, 10) }

function closeModal() {
  showModal.value  = false
  modalDate.value  = todayIso()
  modalError.value = ''
}

async function submitSession() {
  modalSubmitting.value = true
  modalError.value      = ''
  try {
    const { data } = await api.post(`/lecturer/courses/${courseId}/sessions`, { classDate: modalDate.value })
    closeModal()
    router.push({ name: 'active-session', params: { sessionId: data.id } })
  } catch (err) {
    modalError.value = err.response?.status === 409
      ? 'A session already exists for this date. Choose a different date.'
      : 'Failed to start session. Please try again.'
  } finally {
    modalSubmitting.value = false
  }
}

async function fetchStudents() {
  studentsLoading.value = true
  studentsError.value   = false
  try {
    const { data } = await api.get(`/lecturer/courses/${courseId}/students`)
    students.value = data
  } catch { studentsError.value = true }
  finally  { studentsLoading.value = false }
}

async function fetchSessions() {
  sessionsLoading.value = true
  sessionsError.value   = false
  try {
    const { data } = await api.get(`/lecturer/courses/${courseId}/sessions`)
    sessions.value = data
  } catch { sessionsError.value = true }
  finally  { sessionsLoading.value = false }
}

async function fetchAnalytics() {
  analyticsLoading.value = true
  analyticsError.value   = false
  try {
    const { data } = await api.get(`/lecturer/courses/${courseId}/analytics`)
    analyticsData.value = data
  } catch {
    analyticsError.value = true
  } finally {
    analyticsLoading.value = false
  }
  if (!analyticsError.value && analyticsData.value.length > 0) {
    await nextTick()
    renderChart()
  }
}

function renderChart() {
  if (!chartCanvas.value || analyticsData.value.length === 0) return
  if (chartInstance) { chartInstance.destroy(); chartInstance = null }

  const labels = analyticsData.value.map(r => r.studentName.split(' ')[0])
  const rates  = analyticsData.value.map(r => r.attendanceRate)
  const colors = analyticsData.value.map(r => r.lowAttendance ? '#f87171' : '#3b82f6')

  chartInstance = new Chart(chartCanvas.value, {
    type: 'bar',
    data: {
      labels,
      datasets: [{
        label: 'Attendance %',
        data: rates,
        backgroundColor: colors,
        borderRadius: 4,
      }]
    },
    options: {
      responsive: true,
      plugins: {
        legend: { display: false },
        tooltip: {
          callbacks: {
            label: ctx => `${analyticsData.value[ctx.dataIndex].studentName}: ${ctx.parsed.y}%`
          }
        }
      },
      scales: {
        y: {
          min: 0,
          max: 100,
          ticks: { callback: v => v + '%' }
        }
      }
    }
  })
}

async function switchToAnalytics() {
  activeTab.value = 'analytics'
  if (analyticsData.value.length === 0 && !analyticsLoading.value) {
    await fetchAnalytics()
  } else {
    await nextTick()
    renderChart()
  }
}

function navigateToSession(session) {
  const name = session.status === 'OPEN' ? 'active-session' : 'session-detail'
  router.push({ name, params: { sessionId: session.id } })
}

function formatDate(dateStr) {
  return new Date(dateStr + 'T00:00:00').toLocaleDateString('en-US', { year: 'numeric', month: 'short', day: 'numeric' })
}

async function fetchCourseInfo() {
  if (courseName.value && courseCode.value) return
  try {
    const { data } = await api.get('/lecturer/courses')
    const match = data.find(c => String(c.id) === String(courseId))
    if (match) { courseName.value = match.name; courseCode.value = match.courseCode }
  } catch {
    if (!courseName.value) courseName.value = 'Course'
  }
}

onMounted(() => {
  fetchCourseInfo()
  fetchStudents()
  fetchSessions()
})
</script>

<style scoped>
.tab-count {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 20px;
  height: 18px;
  padding: 0 0.3125rem;
  background: var(--border);
  color: var(--text-secondary);
  border-radius: var(--radius-full);
  font-size: 0.6875rem;
  font-weight: 600;
  margin-left: 0.375rem;
}
.tab.active .tab-count {
  background: var(--primary-surface);
  color: var(--primary);
}
.row-low-attendance td {
  background: #fff7ed;
}
.rate-bar-track {
  flex: 1;
  height: 6px;
  background: var(--border);
  border-radius: var(--radius-full);
  overflow: hidden;
}
.rate-bar-fill {
  height: 100%;
  border-radius: var(--radius-full);
  transition: width 0.3s ease;
}
.rate-bar-ok  { background: var(--primary); }
.rate-bar-low { background: #f87171; }
</style>
