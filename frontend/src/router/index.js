import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth.js'
import HealthCheck from '../views/HealthCheck.vue'
import LoginView from '../views/LoginView.vue'
import AdminDashboard from '../views/admin/AdminDashboard.vue'
import InviteLecturerView from '../views/admin/InviteLecturerView.vue'
import AdminCoursesView from '../views/admin/AdminCoursesView.vue'
import AdminStudentsView from '../views/admin/AdminStudentsView.vue'
import AcceptInviteView from '../views/AcceptInviteView.vue'
import LecturerDashboard from '../views/lecturer/LecturerDashboard.vue'
import CourseDetailView from '../views/lecturer/CourseDetailView.vue'
import SessionDetailView from '../views/lecturer/SessionDetailView.vue'
import ActiveSessionView from '../views/lecturer/ActiveSessionView.vue'
import CheckInView from '../views/CheckInView.vue'
import NotFoundView from '../views/NotFoundView.vue'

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
  // ── Admin ──
  {
    path: '/admin/dashboard',
    name: 'admin-dashboard',
    component: AdminDashboard,
    meta: { requiresAuth: true, role: 'ADMIN' },
  },
  {
    path: '/admin/lecturers',
    name: 'admin-lecturers',
    component: InviteLecturerView,
    meta: { requiresAuth: true, role: 'ADMIN' },
  },
  {
    path: '/admin/courses',
    name: 'admin-courses',
    component: AdminCoursesView,
    meta: { requiresAuth: true, role: 'ADMIN' },
  },
  {
    path: '/admin/students',
    name: 'admin-students',
    component: AdminStudentsView,
    meta: { requiresAuth: true, role: 'ADMIN' },
  },
  // ── Invite (public) ──
  {
    path: '/invite/:token',
    name: 'accept-invite',
    component: AcceptInviteView,
    meta: { guestOnly: true },
  },
  // ── Lecturer ──
  {
    path: '/lecturer/dashboard',
    name: 'lecturer-dashboard',
    component: LecturerDashboard,
    meta: { requiresAuth: true, role: 'LECTURER' },
  },
  {
    path: '/lecturer/courses/:courseId',
    name: 'course-detail',
    component: CourseDetailView,
    meta: { requiresAuth: true, role: 'LECTURER' },
  },
  {
    path: '/lecturer/sessions/:sessionId',
    name: 'session-detail',
    component: SessionDetailView,
    meta: { requiresAuth: true, role: 'LECTURER' },
  },
  {
    path: '/lecturer/sessions/:sessionId/active',
    name: 'active-session',
    component: ActiveSessionView,
    meta: { requiresAuth: true, role: 'LECTURER' },
  },
  // ── Check-in (public — no auth required) ──
  {
    path: '/checkin/:token',
    name: 'checkin',
    component: CheckInView,
  },
  // ── Catch-all 404 ──
  {
    path: '/:pathMatch(.*)*',
    name: 'not-found',
    component: NotFoundView,
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

router.beforeEach((to) => {
  const authStore = useAuthStore()

  if (to.meta.guestOnly && authStore.isAuthenticated) {
    if (authStore.isAdmin) return { name: 'admin-dashboard' }
    if (authStore.isLecturer) return { name: 'lecturer-dashboard' }
  }

  if (to.meta.requiresAuth && !authStore.isAuthenticated) {
    return { name: 'login' }
  }

  if (to.meta.role && authStore.role !== to.meta.role) {
    return { name: 'login' }
  }
})

export default router
