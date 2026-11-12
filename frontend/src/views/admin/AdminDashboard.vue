<template>
  <div class="page-content">
    <div class="page-hdr">
      <div>
        <h1 class="page-title">Overview</h1>
        <p class="page-subtitle">System-wide statistics at a glance</p>
      </div>
      <router-link :to="{ name: 'admin-lecturers' }" class="btn btn-primary">
        <Users :size="15" />
        Manage Lecturers
      </router-link>
    </div>

    <div v-if="loading" class="grid-stats">
      <div v-for="n in 3" :key="n" class="skeleton" style="height: 118px;" />
    </div>

    <div v-else-if="error" class="alert alert-error">
      {{ error }}
      <button class="btn btn-sm btn-danger-soft" style="margin-left: auto;" @click="fetchStats">Retry</button>
    </div>

    <div v-else class="grid-stats">
      <div class="stat-card">
        <div class="stat-icon-wrap" style="background:#eef2ff;">
          <Users :size="18" color="#6366f1" />
        </div>
        <div class="stat-label">Lecturers</div>
        <div class="stat-value">{{ stats.lecturerCount }}</div>
      </div>

      <div class="stat-card">
        <div class="stat-icon-wrap" style="background:#f0fdf4;">
          <BookOpen :size="18" color="#16a34a" />
        </div>
        <div class="stat-label">Courses</div>
        <div class="stat-value">{{ stats.courseCount }}</div>
      </div>

      <div class="stat-card">
        <div class="stat-icon-wrap" style="background:#eff6ff;">
          <GraduationCap :size="18" color="#2563eb" />
        </div>
        <div class="stat-label">Students</div>
        <div class="stat-value">{{ stats.studentCount }}</div>
      </div>
    </div>

    <div style="margin-top: 1.75rem;">
      <h2 style="font-size: var(--text-sm); font-weight: 600; color: var(--text-secondary); text-transform: uppercase; letter-spacing: 0.05em; margin: 0 0 0.875rem;">Quick actions</h2>
      <div class="card" style="max-width: 480px;">
        <router-link :to="{ name: 'admin-lecturers' }" class="quick-action">
          <div class="qa-icon">
            <Users :size="18" color="#6366f1" />
          </div>
          <div class="qa-body">
            <div class="qa-title">Manage Lecturers</div>
            <div class="qa-sub">Invite new lecturers and view account status</div>
          </div>
          <ChevronRight :size="17" color="var(--text-muted)" />
        </router-link>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '../../services/api.js'
import { Users, BookOpen, GraduationCap, ChevronRight } from 'lucide-vue-next'

const stats   = ref({ lecturerCount: 0, courseCount: 0, studentCount: 0 })
const loading = ref(true)
const error   = ref('')

async function fetchStats() {
  loading.value = true
  error.value   = ''
  try {
    const { data } = await api.get('/admin/dashboard')
    stats.value = data
  } catch {
    error.value = 'Could not load dashboard stats. Please try again.'
  } finally {
    loading.value = false
  }
}

onMounted(fetchStats)
</script>

<style scoped>
.quick-action {
  display: flex;
  align-items: center;
  gap: 0.875rem;
  padding: 1rem 1.25rem;
  text-decoration: none;
  transition: background 0.15s;
  border-radius: var(--radius-lg);
}
.quick-action:hover { background: var(--bg); }

.qa-icon {
  width: 36px;
  height: 36px;
  background: var(--primary-surface);
  border-radius: var(--radius);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.qa-body  { flex: 1; }
.qa-title { font-size: var(--text-sm); font-weight: 600; color: var(--text); }
.qa-sub   { font-size: var(--text-xs); color: var(--text-secondary); margin-top: 0.125rem; }
</style>
