import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth.js'
import HealthCheck from '../views/HealthCheck.vue'
import LoginView from '../views/LoginView.vue'
import AdminDashboard from '../views/admin/AdminDashboard.vue'

const routes = [
  {
    path: '/',
    name: 'health',
    component: HealthCheck,
  },
  {
    path: '/login',
    name: 'login',
    component: LoginView,
    meta: { guestOnly: true },
  },
  {
    path: '/admin/dashboard',
    name: 'admin-dashboard',
    component: AdminDashboard,
    meta: { requiresAuth: true, role: 'ADMIN' },
  },
  // Phase 3: /invite/:token, /lecturer/dashboard
  // Phase 5: /sessions/:sessionId/live
  // Phase 7: /checkin/:token (public)
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

router.beforeEach((to) => {
  const authStore = useAuthStore()

  // Already logged in — redirect away from login page to role dashboard
  if (to.meta.guestOnly && authStore.isAuthenticated) {
    if (authStore.isAdmin) return { name: 'admin-dashboard' }
  }

  // Protected route — must be authenticated
  if (to.meta.requiresAuth && !authStore.isAuthenticated) {
    return { name: 'login' }
  }

  // Role check — user doesn't have the required role
  if (to.meta.role && authStore.role !== to.meta.role) {
    return { name: 'login' }
  }
})

export default router
