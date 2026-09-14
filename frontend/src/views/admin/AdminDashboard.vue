<template>
  <div class="dashboard-page">
    <header class="dashboard-header">
      <div class="header-content">
        <div>
          <h1>Welcome, {{ authStore.name }}</h1>
          <p class="subtitle">Admin Dashboard</p>
        </div>
        <button class="logout-button" @click="logout">Sign out</button>
      </div>
    </header>

    <main class="dashboard-main">
      <nav class="quick-nav">
        <router-link :to="{ name: 'admin-lecturers' }" class="nav-card">
          <span class="nav-icon">👨‍🏫</span>
          <span>Manage Lecturers</span>
        </router-link>
      </nav>

      <div v-if="loading" class="stats-grid">
        <div v-for="n in 3" :key="n" class="stat-card skeleton"></div>
      </div>

      <div v-else-if="error" class="error-message" role="alert">
        {{ error }}
        <button class="retry-link" @click="fetchStats">Try again</button>
      </div>

      <div v-else class="stats-grid">
        <div class="stat-card">
          <span class="stat-icon">👨‍🏫</span>
          <div class="stat-body">
            <p class="stat-label">Total Lecturers</p>
            <p class="stat-value">{{ stats.lecturerCount }}</p>
          </div>
        </div>

        <div class="stat-card">
          <span class="stat-icon">📚</span>
          <div class="stat-body">
            <p class="stat-label">Total Courses</p>
            <p class="stat-value">{{ stats.courseCount }}</p>
          </div>
        </div>

        <div class="stat-card">
          <span class="stat-icon">🎓</span>
          <div class="stat-body">
            <p class="stat-label">Total Students</p>
            <p class="stat-value">{{ stats.studentCount }}</p>
          </div>
        </div>
      </div>
    </main>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '../../stores/auth.js'
import api from '../../services/api.js'

const router = useRouter()
const authStore = useAuthStore()

const stats = ref({ lecturerCount: 0, courseCount: 0, studentCount: 0 })
const loading = ref(true)
const error = ref('')

async function fetchStats() {
  loading.value = true
  error.value = ''
  try {
    const { data } = await api.get('/admin/dashboard')
    stats.value = data
  } catch {
    error.value = 'Could not load dashboard stats. Please try again.'
  } finally {
    loading.value = false
  }
}

function logout() {
  authStore.clearAuth()
  router.push({ name: 'login' })
}

onMounted(fetchStats)
</script>

<style scoped>
.dashboard-page {
  min-height: 100vh;
  background: #f5f7fa;
}

.dashboard-header {
  background: linear-gradient(135deg, #4f46e5 0%, #7c3aed 100%);
  color: #fff;
  padding: 1.5rem 2rem;
}

.header-content {
  max-width: 900px;
  margin: 0 auto;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.header-content h1 {
  font-size: 1.5rem;
  font-weight: 600;
  margin: 0 0 0.25rem;
}

.subtitle {
  font-size: 0.85rem;
  opacity: 0.8;
  margin: 0;
}

.logout-button {
  background: rgba(255, 255, 255, 0.15);
  border: 1px solid rgba(255, 255, 255, 0.35);
  color: #fff;
  padding: 0.5rem 1rem;
  border-radius: 6px;
  font-size: 0.875rem;
  font-weight: 500;
  cursor: pointer;
  transition: background 0.15s;
}

.logout-button:hover {
  background: rgba(255, 255, 255, 0.25);
}

.dashboard-main {
  max-width: 900px;
  margin: 2.5rem auto;
  padding: 0 2rem;
  display: flex;
  flex-direction: column;
  gap: 1.75rem;
}

.quick-nav {
  display: flex;
  gap: 1rem;
  flex-wrap: wrap;
}

.nav-card {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  background: #fff;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  padding: 0.7rem 1.2rem;
  font-size: 0.875rem;
  font-weight: 500;
  color: #374151;
  text-decoration: none;
  transition: border-color 0.15s, box-shadow 0.15s;
}

.nav-card:hover {
  border-color: #4f46e5;
  box-shadow: 0 0 0 3px rgba(79, 70, 229, 0.08);
  color: #4f46e5;
}

.nav-icon { font-size: 1.1rem; }

.stats-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: 1.25rem;
}

.stat-card {
  background: #fff;
  border-radius: 10px;
  box-shadow: 0 1px 6px rgba(0, 0, 0, 0.07);
  padding: 1.5rem;
  display: flex;
  align-items: center;
  gap: 1rem;
}

.stat-icon {
  font-size: 2rem;
  line-height: 1;
}

.stat-label {
  font-size: 0.8rem;
  color: #6b7280;
  font-weight: 500;
  margin: 0 0 0.25rem;
  text-transform: uppercase;
  letter-spacing: 0.04em;
}

.stat-value {
  font-size: 2rem;
  font-weight: 600;
  color: #111827;
  margin: 0;
  line-height: 1;
}

.skeleton {
  height: 100px;
  background: linear-gradient(90deg, #e5e7eb 25%, #f3f4f6 50%, #e5e7eb 75%);
  background-size: 200% 100%;
  animation: shimmer 1.4s infinite;
}

@keyframes shimmer {
  0% { background-position: 200% 0; }
  100% { background-position: -200% 0; }
}

.error-message {
  background: #fef2f2;
  border: 1px solid #fecaca;
  color: #b91c1c;
  border-radius: 8px;
  padding: 1rem 1.25rem;
  display: flex;
  align-items: center;
  gap: 1rem;
}

.retry-link {
  background: none;
  border: 1px solid #b91c1c;
  color: #b91c1c;
  padding: 0.3rem 0.7rem;
  border-radius: 4px;
  font-size: 0.85rem;
  cursor: pointer;
  white-space: nowrap;
}

.retry-link:hover {
  background: #fecaca;
}
</style>
