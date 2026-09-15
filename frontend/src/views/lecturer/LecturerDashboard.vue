<template>
  <div class="dashboard-page">
    <header class="dashboard-header">
      <div class="header-content">
        <div>
          <h1>Welcome, {{ authStore.name }}</h1>
          <p class="subtitle">Lecturer Dashboard</p>
        </div>
        <button class="logout-button" @click="logout">Sign out</button>
      </div>
    </header>

    <main class="dashboard-main">
      <h2 class="section-title">Your Courses</h2>

      <div v-if="loading" class="courses-grid">
        <div v-for="n in 2" :key="n" class="course-card skeleton"></div>
      </div>

      <div v-else-if="error" class="error-message" role="alert">
        Could not load your courses.
        <button class="retry-link" @click="fetchCourses">Try again</button>
      </div>

      <div v-else-if="courses.length === 0" class="empty-state">
        <p>No courses assigned yet.</p>
        <p class="empty-sub">Contact your administrator to get courses assigned to your account.</p>
      </div>

      <div v-else class="courses-grid">
        <router-link
          v-for="course in courses"
          :key="course.id"
          :to="{ name: 'course-detail', params: { courseId: course.id }, query: { name: course.name, code: course.courseCode } }"
          class="course-card"
        >
          <span class="course-code-badge">{{ course.courseCode }}</span>
          <h3 class="course-name">{{ course.name }}</h3>
          <span class="view-link">View course →</span>
        </router-link>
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

const courses = ref([])
const loading = ref(true)
const error = ref(false)

async function fetchCourses() {
  loading.value = true
  error.value = false
  try {
    const { data } = await api.get('/lecturer/courses')
    courses.value = data
  } catch {
    error.value = true
  } finally {
    loading.value = false
  }
}

function logout() {
  authStore.clearAuth()
  router.push({ name: 'login' })
}

onMounted(fetchCourses)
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

.logout-button:hover { background: rgba(255, 255, 255, 0.25); }

.dashboard-main {
  max-width: 900px;
  margin: 2.5rem auto;
  padding: 0 2rem;
}

.section-title {
  font-size: 1rem;
  font-weight: 600;
  color: #374151;
  margin: 0 0 1.25rem;
}

.courses-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: 1.25rem;
}

.course-card {
  display: block;
  text-decoration: none;
  background: #fff;
  border-radius: 10px;
  box-shadow: 0 1px 6px rgba(0, 0, 0, 0.07);
  padding: 1.5rem;
  border-left: 4px solid #4f46e5;
  transition: box-shadow 0.15s;
}

.course-card:hover {
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.1);
}

.course-card:hover .view-link {
  color: #4f46e5;
}

.course-code-badge {
  display: inline-block;
  background: #ede9fe;
  color: #6d28d9;
  font-size: 0.75rem;
  font-weight: 600;
  padding: 0.2rem 0.5rem;
  border-radius: 4px;
  margin-bottom: 0.6rem;
}

.course-name {
  font-size: 1rem;
  font-weight: 600;
  color: #111827;
  margin: 0 0 0.6rem;
}

.view-link {
  font-size: 0.8rem;
  color: #9ca3af;
  transition: color 0.15s;
}

/* Skeleton */
.skeleton {
  height: 110px;
  background: linear-gradient(90deg, #e5e7eb 25%, #f3f4f6 50%, #e5e7eb 75%);
  background-size: 200% 100%;
  animation: shimmer 1.4s infinite;
}

@keyframes shimmer {
  0% { background-position: 200% 0; }
  100% { background-position: -200% 0; }
}

/* Error */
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

.retry-link:hover { background: #fecaca; }

/* Empty */
.empty-state {
  text-align: center;
  padding: 3rem 1rem;
  color: #6b7280;
}

.empty-state p { margin: 0 0 0.5rem; }
.empty-sub { font-size: 0.875rem; color: #9ca3af; }
</style>
