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
          <h1>{{ session ? formatDate(session.classDate) : 'Session' }}</h1>
          <p class="subtitle">
            <span v-if="session" class="header-code-badge">{{ session.courseCode }}</span>
            <span v-if="session" class="header-status"> — {{ session.status === 'OPEN' ? 'Open' : 'Closed' }}</span>
          </p>
        </div>
        <button class="logout-button" @click="logout">Sign out</button>
      </div>
    </header>

    <main class="page-main">
      <div v-if="loading" class="coming-soon-card">
        <p class="coming-soon-text">Loading session…</p>
      </div>

      <div v-else-if="loadError" class="error-message" role="alert">
        Could not load session.
        <button class="retry-link" @click="loadSession">Try again</button>
      </div>

      <div v-else-if="session">
        <!-- Session info card -->
        <div class="info-card">
          <div class="info-row">
            <span class="info-label">Course</span>
            <span class="info-value">{{ session.courseName }}</span>
          </div>
          <div class="info-row">
            <span class="info-label">Date</span>
            <span class="info-value">{{ formatDate(session.classDate) }}</span>
          </div>
          <div class="info-row">
            <span class="info-label">Status</span>
            <span class="badge" :class="session.status === 'OPEN' ? 'badge-green' : 'badge-grey'">
              {{ session.status === 'OPEN' ? 'Open' : 'Closed' }}
            </span>
          </div>
          <div v-if="session.status === 'OPEN'" class="info-row">
            <span class="info-label">Expires at</span>
            <span class="info-value">{{ formatDateTime(session.expiresAt) }}</span>
          </div>
        </div>

        <!-- Attendance table — Phase 8 -->
        <div class="coming-soon-card">
          <p class="coming-soon-icon">📋</p>
          <h2>Attendance Record</h2>
          <p class="coming-soon-text">
            Present/absent roster, manual override, and CSV export will be available here in Phase 8.
          </p>
        </div>
      </div>
    </main>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '../../stores/auth.js'
import api from '../../services/api.js'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

const sessionId = route.params.sessionId

const session = ref(null)
const loading = ref(true)
const loadError = ref(false)

async function loadSession() {
  loading.value = true
  loadError.value = false
  try {
    const { data } = await api.get(`/lecturer/sessions/${sessionId}`)
    session.value = data
  } catch {
    loadError.value = true
  } finally {
    loading.value = false
  }
}

function formatDate(dateStr) {
  const date = new Date(dateStr + 'T00:00:00')
  return date.toLocaleDateString('en-US', { year: 'numeric', month: 'short', day: 'numeric' })
}

function formatDateTime(dateTimeStr) {
  return new Date(dateTimeStr).toLocaleTimeString('en-US', {
    hour: '2-digit', minute: '2-digit',
  })
}

function logout() {
  authStore.clearAuth()
  router.push({ name: 'login' })
}

onMounted(loadSession)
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

/* Info card */
.info-card {
  background: #fff;
  border-radius: 10px;
  box-shadow: 0 1px 6px rgba(0, 0, 0, 0.07);
  padding: 1.5rem 1.75rem;
  margin-bottom: 1.5rem;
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

/* Badges */
.badge {
  display: inline-block;
  padding: 0.2rem 0.6rem;
  border-radius: 999px;
  font-size: 0.75rem;
  font-weight: 600;
}

.badge-green { background: #dcfce7; color: #15803d; }
.badge-grey  { background: #f3f4f6; color: #6b7280; }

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

.coming-soon-card {
  background: #fff;
  border-radius: 10px;
  box-shadow: 0 1px 6px rgba(0, 0, 0, 0.07);
  padding: 3rem;
  text-align: center;
}

.coming-soon-icon { font-size: 2.5rem; margin: 0 0 1rem; }

.coming-soon-card h2 {
  font-size: 1.15rem;
  font-weight: 600;
  color: #111827;
  margin: 0 0 0.75rem;
}

.coming-soon-text {
  font-size: 0.9rem;
  color: #6b7280;
  max-width: 420px;
  margin: 0 auto;
  line-height: 1.6;
}
</style>
