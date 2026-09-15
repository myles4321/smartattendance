<template>
  <div class="page">
    <header class="page-header">
      <div class="header-content">
        <div>
          <div class="header-top">
            <router-link :to="{ name: 'lecturer-dashboard' }" class="back-link">← My Courses</router-link>
          </div>
          <h1>Session Detail</h1>
          <p class="subtitle">Attendance record</p>
        </div>
        <button class="logout-button" @click="logout">Sign out</button>
      </div>
    </header>

    <main class="page-main">
      <div class="coming-soon-card">
        <p class="coming-soon-icon">📋</p>
        <h2>Coming in Phase 8</h2>
        <p class="coming-soon-text">
          Full session detail — present/absent roster, manual override, and CSV export — will be implemented here.
        </p>
      </div>
    </main>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'
import { useAuthStore } from '../../stores/auth.js'

const router = useRouter()
const authStore = useAuthStore()

function logout() {
  authStore.clearAuth()
  router.push({ name: 'login' })
}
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

.subtitle {
  font-size: 0.85rem;
  opacity: 0.8;
  margin: 0;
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
