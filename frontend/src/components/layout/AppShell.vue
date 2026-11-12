<template>
  <div class="shell">
    <aside class="sidebar">
      <div class="logo">
        <div class="logo-mark">
          <GraduationCap :size="16" color="#fff" />
        </div>
        <span class="logo-text">SmartAttendance</span>
      </div>

      <nav class="nav" aria-label="Main navigation">
        <router-link
          v-for="item in navItems"
          :key="item.to"
          :to="item.to"
          class="nav-link"
          :class="{ active: isActive(item) }"
        >
          <component :is="item.icon" :size="17" />
          <span>{{ item.label }}</span>
        </router-link>
      </nav>

      <div class="sidebar-footer">
        <div class="user-row">
          <div class="avatar" aria-hidden="true">{{ initials }}</div>
          <div class="user-info">
            <div class="user-name">{{ authStore.name }}</div>
            <div class="user-role">{{ roleLabel }}</div>
          </div>
          <button class="logout-btn" title="Sign out" @click="logout">
            <LogOut :size="15" />
          </button>
        </div>
      </div>
    </aside>

    <div class="main">
      <slot />
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '../../stores/auth.js'
import { LayoutDashboard, Users, GraduationCap, LogOut, BookOpen, UserPlus } from 'lucide-vue-next'

const route     = useRoute()
const router    = useRouter()
const authStore = useAuthStore()

const adminNav = [
  { label: 'Overview',  to: '/admin/dashboard', icon: LayoutDashboard },
  { label: 'Lecturers', to: '/admin/lecturers',  icon: Users },
  { label: 'Courses',   to: '/admin/courses',    icon: BookOpen },
  { label: 'Students',  to: '/admin/students',   icon: UserPlus },
]

const lecturerNav = [
  { label: 'Dashboard', to: '/lecturer/dashboard', icon: LayoutDashboard },
]

const navItems = computed(() => authStore.isAdmin ? adminNav : lecturerNav)

function isActive(item) {
  return route.path === item.to || route.path.startsWith(item.to + '/')
}

const initials = computed(() => {
  return (authStore.name || '')
    .split(' ')
    .map(n => n[0])
    .join('')
    .toUpperCase()
    .slice(0, 2)
})

const roleLabel = computed(() => authStore.isAdmin ? 'Administrator' : 'Lecturer')

function logout() {
  authStore.clearAuth()
  router.push({ name: 'login' })
}
</script>

<style scoped>
.shell {
  display: flex;
  min-height: 100vh;
}

/* ─── Sidebar ──────────────────────────────────── */
.sidebar {
  width: var(--sidebar-w);
  min-width: var(--sidebar-w);
  background: var(--sidebar-bg);
  display: flex;
  flex-direction: column;
  position: sticky;
  top: 0;
  height: 100vh;
  overflow: hidden;
}

.logo {
  display: flex;
  align-items: center;
  gap: 0.625rem;
  padding: 1.125rem 1rem;
  border-bottom: 1px solid rgba(255,255,255,0.06);
  flex-shrink: 0;
}

.logo-mark {
  width: 28px;
  height: 28px;
  background: var(--primary);
  border-radius: 7px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.logo-text {
  font-size: 0.875rem;
  font-weight: 600;
  color: #f1f5f9;
  letter-spacing: -0.01em;
}

.nav {
  flex: 1;
  padding: 0.625rem 0.5rem;
  display: flex;
  flex-direction: column;
  gap: 2px;
  overflow-y: auto;
}

.nav-link {
  display: flex;
  align-items: center;
  gap: 0.625rem;
  padding: 0.5625rem 0.75rem;
  border-radius: var(--radius);
  text-decoration: none;
  font-size: 0.875rem;
  font-weight: 500;
  color: var(--sidebar-text);
  border-left: 2px solid transparent;
  transition: background 0.15s, color 0.15s;
}
.nav-link:hover   { background: var(--sidebar-hover); color: #e2e8f0; }
.nav-link.active  { background: var(--sidebar-active); color: var(--sidebar-text-active); border-left-color: var(--sidebar-active-line); }

.sidebar-footer {
  flex-shrink: 0;
  padding: 0.75rem;
  border-top: 1px solid rgba(255,255,255,0.06);
}

.user-row {
  display: flex;
  align-items: center;
  gap: 0.625rem;
}

.avatar {
  width: 30px;
  height: 30px;
  background: rgba(255,255,255,0.1);
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 0.625rem;
  font-weight: 700;
  color: #e2e8f0;
  letter-spacing: 0.03em;
  flex-shrink: 0;
}

.user-info { flex: 1; min-width: 0; }
.user-name {
  font-size: 0.8125rem;
  font-weight: 500;
  color: #e2e8f0;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.user-role { font-size: 0.6875rem; color: var(--sidebar-text); }

.logout-btn {
  background: none;
  border: none;
  cursor: pointer;
  color: var(--sidebar-text);
  padding: 0.3125rem;
  border-radius: 5px;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: background 0.15s, color 0.15s;
  flex-shrink: 0;
}
.logout-btn:hover { background: rgba(255,255,255,0.08); color: #e2e8f0; }

/* ─── Main content ─────────────────────────────── */
.main {
  flex: 1;
  min-width: 0;
  overflow-y: auto;
  min-height: 100vh;
}

/* ─── Responsive — mobile top bar ─────────────── */
@media (max-width: 768px) {
  .shell { flex-direction: column; }

  .sidebar {
    width: 100%;
    height: auto;
    position: sticky;
    top: 0;
    flex-direction: row;
    align-items: stretch;
    z-index: 10;
  }

  .logo { padding: 0.75rem 1rem; border-bottom: none; border-right: 1px solid rgba(255,255,255,0.06); }
  .logo-text { display: none; }

  .nav {
    flex-direction: row;
    padding: 0;
    align-items: stretch;
    overflow-x: auto;
  }

  .nav-link {
    flex-direction: column;
    gap: 0.1875rem;
    padding: 0.625rem 0.875rem;
    font-size: 0.6875rem;
    border-left: none;
    border-bottom: 2px solid transparent;
    border-radius: 0;
  }
  .nav-link.active { border-left: none; border-bottom-color: var(--sidebar-active-line); }

  .sidebar-footer {
    margin-left: auto;
    border-top: none;
    border-left: 1px solid rgba(255,255,255,0.06);
    padding: 0.625rem 0.75rem;
    display: flex;
    align-items: center;
  }

  .user-info { display: none; }
}
</style>
