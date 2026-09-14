import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth.js'
import HealthCheck from '../views/HealthCheck.vue'

const routes = [
  {
    path: '/',
    name: 'health',
    component: HealthCheck,
  },
  // Routes for future phases will be added here:
  // Phase 2: /login, /admin/dashboard
  // Phase 3: /invite/:token, /lecturer/dashboard
  // Phase 5: /sessions/:sessionId/live
  // Phase 7: /checkin/:token (public)
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

// Navigation guard — will be expanded in Phase 2 with real auth checks
router.beforeEach((to) => {
  const authStore = useAuthStore()
  const publicRoutes = ['health', 'checkin', 'accept-invite']

  if (!publicRoutes.includes(to.name) && !authStore.isAuthenticated) {
    // Redirect to login once the login page exists (Phase 2)
    // For Phase 0, allow all navigation so we can test freely
  }
})

export default router
