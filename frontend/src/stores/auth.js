import { defineStore } from 'pinia'
import { ref, computed } from 'vue'

export const useAuthStore = defineStore('auth', () => {
  // State — persisted to localStorage so page refresh keeps the user logged in
  const token = ref(localStorage.getItem('token') || null)
  const role = ref(localStorage.getItem('role') || null)
  const name = ref(localStorage.getItem('name') || null)

  // Getters
  const isAuthenticated = computed(() => !!token.value)
  const isAdmin = computed(() => role.value === 'ADMIN')
  const isLecturer = computed(() => role.value === 'LECTURER')

  // Actions
  function setAuth(authToken, userRole, userName) {
    token.value = authToken
    role.value = userRole
    name.value = userName
    localStorage.setItem('token', authToken)
    localStorage.setItem('role', userRole)
    localStorage.setItem('name', userName)
  }

  function clearAuth() {
    token.value = null
    role.value = null
    name.value = null
    localStorage.removeItem('token')
    localStorage.removeItem('role')
    localStorage.removeItem('name')
  }

  return { token, role, name, isAuthenticated, isAdmin, isLecturer, setAuth, clearAuth }
})
