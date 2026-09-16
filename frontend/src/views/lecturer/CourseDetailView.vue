<template>
  <div class="page">
    <header class="page-header">
      <div class="header-content">
        <div>
          <div class="header-top">
            <router-link :to="{ name: 'lecturer-dashboard' }" class="back-link">← My Courses</router-link>
          </div>
          <h1>{{ courseName }}</h1>
          <p class="subtitle">
            <span class="header-code-badge">{{ courseCode }}</span>
          </p>
        </div>
        <button class="logout-button" @click="logout">Sign out</button>
      </div>
    </header>

    <main class="page-main">
      <!-- Tabs -->
      <div class="tabs">
        <button
          class="tab-button"
          :class="{ active: activeTab === 'students' }"
          @click="activeTab = 'students'"
        >Students</button>
        <button
          class="tab-button"
          :class="{ active: activeTab === 'sessions' }"
          @click="activeTab = 'sessions'"
        >Sessions</button>
      </div>

      <!-- Students tab -->
      <section v-if="activeTab === 'students'" class="card">
        <div class="card-header">
          <h2>Enrolled Students</h2>
          <span v-if="!studentsLoading && !studentsError" class="count-badge">
            {{ students.length }} student{{ students.length !== 1 ? 's' : '' }}
          </span>
        </div>

        <div v-if="studentsLoading" class="table-skeleton">
          <div v-for="n in 5" :key="n" class="skeleton-row"></div>
        </div>

        <div v-else-if="studentsError" class="error-message" role="alert">
          Could not load students.
          <button class="retry-link" @click="fetchStudents">Try again</button>
        </div>

        <div v-else-if="students.length === 0" class="empty-state">
          No students enrolled in this course yet.
        </div>

        <table v-else class="data-table">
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
              <td>{{ student.name }}</td>
              <td class="mono-cell">{{ student.studentId }}</td>
              <td class="muted-cell">{{ student.email }}</td>
              <td>
                <span class="badge" :class="student.hasFaceProfile ? 'badge-green' : 'badge-grey'">
                  {{ student.hasFaceProfile ? 'Enrolled' : 'Not enrolled' }}
                </span>
              </td>
            </tr>
          </tbody>
        </table>
      </section>

      <!-- Sessions tab -->
      <section v-if="activeTab === 'sessions'" class="card">
        <div class="card-header">
          <h2>Attendance Sessions</h2>
          <button class="start-session-button" @click="showModal = true">
            + Start New Session
          </button>
        </div>

        <div v-if="sessionsLoading" class="table-skeleton">
          <div v-for="n in 3" :key="n" class="skeleton-row"></div>
        </div>

        <div v-else-if="sessionsError" class="error-message" role="alert">
          Could not load sessions.
          <button class="retry-link" @click="fetchSessions">Try again</button>
        </div>

        <div v-else-if="sessions.length === 0" class="empty-state">
          No sessions yet — start one to begin taking attendance.
        </div>

        <table v-else class="data-table">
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
              class="clickable-row"
              @click="navigateToSession(session)"
            >
              <td>{{ formatDate(session.classDate) }}</td>
              <td>{{ session.presentCount }} / {{ session.totalEnrolled }}</td>
              <td>
                <span class="badge" :class="session.status === 'OPEN' ? 'badge-green' : 'badge-grey'">
                  {{ session.status === 'OPEN' ? 'Open' : 'Closed' }}
                </span>
              </td>
            </tr>
          </tbody>
        </table>
      </section>
    </main>

    <!-- Start New Session modal -->
    <div v-if="showModal" class="modal-backdrop" @click.self="closeModal">
      <div class="modal" role="dialog" aria-modal="true" aria-labelledby="modal-title">
        <h2 id="modal-title" class="modal-title">Start New Session</h2>

        <label class="field-label" for="classDate">Class date</label>
        <input
          id="classDate"
          v-model="modalDate"
          type="date"
          class="date-input"
          :max="maxDate"
        />

        <div v-if="modalError" class="modal-error" role="alert">{{ modalError }}</div>

        <div class="modal-actions">
          <button class="modal-cancel" @click="closeModal">Cancel</button>
          <button
            class="modal-submit"
            :disabled="modalSubmitting || !modalDate"
            @click="submitSession"
          >
            {{ modalSubmitting ? 'Starting…' : 'Start Session' }}
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '../../stores/auth.js'
import api from '../../services/api.js'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

const courseId = route.params.courseId

// Prefer query params passed by the dashboard (avoids an extra request on normal navigation).
// Fall back to fetching the course list if the user navigated directly via a bookmarked URL.
const courseName = ref(route.query.name || '')
const courseCode = ref(route.query.code || '')

const activeTab = ref('students')

const students = ref([])
const studentsLoading = ref(true)
const studentsError = ref(false)

const sessions = ref([])
const sessionsLoading = ref(true)
const sessionsError = ref(false)

// Start New Session modal
const showModal = ref(false)
const modalDate = ref(todayIso())
const modalSubmitting = ref(false)
const modalError = ref('')

// Prevent scheduling sessions in the future beyond today — sensible default
const maxDate = computed(() => todayIso())

function todayIso() {
  return new Date().toISOString().slice(0, 10)
}

function closeModal() {
  showModal.value = false
  modalDate.value = todayIso()
  modalError.value = ''
}

async function submitSession() {
  modalSubmitting.value = true
  modalError.value = ''
  try {
    const { data } = await api.post(`/lecturer/courses/${courseId}/sessions`, {
      classDate: modalDate.value,
    })
    closeModal()
    router.push({ name: 'active-session', params: { sessionId: data.id } })
  } catch (err) {
    if (err.response?.status === 409) {
      modalError.value = 'A session already exists for this date. Choose a different date.'
    } else {
      modalError.value = 'Failed to start session. Please try again.'
    }
  } finally {
    modalSubmitting.value = false
  }
}

async function fetchStudents() {
  studentsLoading.value = true
  studentsError.value = false
  try {
    const { data } = await api.get(`/lecturer/courses/${courseId}/students`)
    students.value = data
  } catch {
    studentsError.value = true
  } finally {
    studentsLoading.value = false
  }
}

async function fetchSessions() {
  sessionsLoading.value = true
  sessionsError.value = false
  try {
    const { data } = await api.get(`/lecturer/courses/${courseId}/sessions`)
    sessions.value = data
  } catch {
    sessionsError.value = true
  } finally {
    sessionsLoading.value = false
  }
}

function navigateToSession(session) {
  const name = session.status === 'OPEN' ? 'active-session' : 'session-detail'
  router.push({ name, params: { sessionId: session.id } })
}

function formatDate(dateStr) {
  const date = new Date(dateStr + 'T00:00:00')
  return date.toLocaleDateString('en-US', { year: 'numeric', month: 'short', day: 'numeric' })
}

function logout() {
  authStore.clearAuth()
  router.push({ name: 'login' })
}

async function fetchCourseInfo() {
  if (courseName.value && courseCode.value) return
  try {
    const { data } = await api.get('/lecturer/courses')
    const match = data.find(c => String(c.id) === String(courseId))
    if (match) {
      courseName.value = match.name
      courseCode.value = match.courseCode
    }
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

.header-top {
  margin-bottom: 0.4rem;
}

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

.subtitle { margin: 0; }

.header-code-badge {
  display: inline-block;
  background: rgba(255, 255, 255, 0.2);
  color: #fff;
  font-size: 0.75rem;
  font-weight: 600;
  padding: 0.15rem 0.5rem;
  border-radius: 4px;
}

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
  display: flex;
  flex-direction: column;
  gap: 0;
}

/* Tabs */
.tabs {
  display: flex;
  gap: 0;
  border-bottom: 2px solid #e5e7eb;
  margin-bottom: 1.5rem;
}

.tab-button {
  padding: 0.65rem 1.25rem;
  background: none;
  border: none;
  font-size: 0.9rem;
  font-weight: 500;
  color: #6b7280;
  cursor: pointer;
  border-bottom: 2px solid transparent;
  margin-bottom: -2px;
  transition: color 0.15s, border-color 0.15s;
}

.tab-button:hover { color: #374151; }

.tab-button.active {
  color: #4f46e5;
  border-bottom-color: #4f46e5;
}

/* Card */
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

.count-badge {
  font-size: 0.8rem;
  font-weight: 500;
  color: #6b7280;
  background: #f3f4f6;
  padding: 0.2rem 0.6rem;
  border-radius: 999px;
}

.start-session-button {
  padding: 0.45rem 1rem;
  background: #4f46e5;
  color: #fff;
  border: none;
  border-radius: 6px;
  font-size: 0.875rem;
  font-weight: 500;
  cursor: pointer;
  transition: background 0.15s;
}

.start-session-button:hover { background: #4338ca; }

/* Modal */
.modal-backdrop {
  position: fixed;
  inset: 0;
  background: rgba(0, 0, 0, 0.4);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 100;
}

.modal {
  background: #fff;
  border-radius: 10px;
  padding: 1.75rem;
  width: 100%;
  max-width: 380px;
  box-shadow: 0 8px 32px rgba(0, 0, 0, 0.18);
}

.modal-title {
  font-size: 1.05rem;
  font-weight: 600;
  color: #111827;
  margin: 0 0 1.25rem;
}

.field-label {
  display: block;
  font-size: 0.8rem;
  font-weight: 600;
  color: #374151;
  margin-bottom: 0.4rem;
  text-transform: uppercase;
  letter-spacing: 0.04em;
}

.date-input {
  width: 100%;
  padding: 0.55rem 0.75rem;
  border: 1px solid #d1d5db;
  border-radius: 6px;
  font-size: 0.9rem;
  color: #111827;
  box-sizing: border-box;
}

.date-input:focus {
  outline: none;
  border-color: #4f46e5;
  box-shadow: 0 0 0 2px rgba(79, 70, 229, 0.15);
}

.modal-error {
  margin-top: 0.75rem;
  background: #fef2f2;
  border: 1px solid #fecaca;
  color: #b91c1c;
  border-radius: 6px;
  padding: 0.5rem 0.75rem;
  font-size: 0.82rem;
}

.modal-actions {
  display: flex;
  justify-content: flex-end;
  gap: 0.75rem;
  margin-top: 1.25rem;
}

.modal-cancel {
  padding: 0.5rem 1rem;
  background: none;
  border: 1px solid #d1d5db;
  border-radius: 6px;
  font-size: 0.875rem;
  color: #374151;
  cursor: pointer;
}
.modal-cancel:hover { background: #f9fafb; }

.modal-submit {
  padding: 0.5rem 1.1rem;
  background: #4f46e5;
  color: #fff;
  border: none;
  border-radius: 6px;
  font-size: 0.875rem;
  font-weight: 500;
  cursor: pointer;
  transition: background 0.15s;
}
.modal-submit:hover:not(:disabled) { background: #4338ca; }
.modal-submit:disabled { opacity: 0.6; cursor: not-allowed; }

/* Table */
.data-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 0.9rem;
}

.data-table th {
  text-align: left;
  font-size: 0.78rem;
  font-weight: 600;
  color: #6b7280;
  text-transform: uppercase;
  letter-spacing: 0.04em;
  padding: 0 0.75rem 0.75rem;
  border-bottom: 1px solid #e5e7eb;
}

.data-table td {
  padding: 0.9rem 0.75rem;
  border-bottom: 1px solid #f3f4f6;
  color: #111827;
}

.data-table tr:last-child td { border-bottom: none; }

.clickable-row { cursor: pointer; }
.clickable-row:hover td { background: #f9fafb; }

.mono-cell {
  font-family: ui-monospace, monospace;
  font-size: 0.85rem;
  color: #374151;
}

.muted-cell { color: #6b7280; font-size: 0.875rem; }

/* Badges */
.badge {
  display: inline-block;
  padding: 0.2rem 0.6rem;
  border-radius: 999px;
  font-size: 0.75rem;
  font-weight: 600;
}

.badge-green { background: #dcfce7; color: #15803d; }
.badge-grey { background: #f3f4f6; color: #6b7280; }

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

/* Skeleton */
.table-skeleton { display: flex; flex-direction: column; gap: 0.75rem; padding-top: 0.5rem; }

.skeleton-row {
  height: 44px;
  border-radius: 6px;
  background: linear-gradient(90deg, #e5e7eb 25%, #f3f4f6 50%, #e5e7eb 75%);
  background-size: 200% 100%;
  animation: shimmer 1.4s infinite;
}

@keyframes shimmer {
  0% { background-position: 200% 0; }
  100% { background-position: -200% 0; }
}

/* Empty */
.empty-state {
  text-align: center;
  color: #9ca3af;
  font-size: 0.9rem;
  padding: 2.5rem;
}
</style>
