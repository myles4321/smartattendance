<template>
  <div class="auth-page">
    <div class="brand-panel" aria-hidden="true">
      <div class="brand-inner">
        <div class="brand-logo">
          <GraduationCap :size="28" color="#fff" />
        </div>
        <h1 class="brand-title">SmartAttendance</h1>
        <p class="brand-tagline">Face-recognition attendance for modern classrooms.</p>

        <ul class="feature-list">
          <li v-for="feat in features" :key="feat" class="feature-item">
            <CheckCircle2 :size="15" />
            <span>{{ feat }}</span>
          </li>
        </ul>
      </div>
    </div>

    <div class="form-panel">
      <div class="form-inner">
        <div class="form-header">
          <h2>Sign in</h2>
          <p>Enter your credentials to continue</p>
        </div>

        <form @submit.prevent="handleLogin" novalidate>
          <div class="form-field" style="margin-bottom: 1rem;">
            <label class="form-label" for="email">Email address</label>
            <input
              id="email"
              v-model="form.email"
              class="form-input"
              type="email"
              placeholder="you@stfx.ca"
              autocomplete="email"
              :disabled="loading"
              required
            />
          </div>

          <div class="form-field" style="margin-bottom: 1.25rem;">
            <label class="form-label" for="password">Password</label>
            <input
              id="password"
              v-model="form.password"
              class="form-input"
              type="password"
              placeholder="••••••••"
              autocomplete="current-password"
              :disabled="loading"
              required
            />
          </div>

          <div v-if="errorMessage" class="alert alert-error" role="alert" style="margin-bottom: 1rem;">
            {{ errorMessage }}
          </div>

          <button type="submit" class="btn btn-primary btn-full btn-lg" :disabled="loading">
            <span v-if="loading" class="spinner" aria-hidden="true"></span>
            <span>{{ loading ? 'Signing in…' : 'Sign in' }}</span>
          </button>
        </form>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth.js'
import api from '../services/api.js'
import { GraduationCap, CheckCircle2 } from 'lucide-vue-next'

const router    = useRouter()
const authStore = useAuthStore()

const form         = ref({ email: '', password: '' })
const loading      = ref(false)
const errorMessage = ref('')

const features = [
  'QR-code session management',
  'AI face-recognition check-in',
  'Real-time attendance dashboard',
  'CSV export & manual override',
]

async function handleLogin() {
  errorMessage.value = ''
  loading.value = true
  try {
    const { data } = await api.post('/auth/login', {
      email:    form.value.email,
      password: form.value.password,
    })
    authStore.setAuth(data.token, data.role, data.name)
    router.push({ name: data.role === 'ADMIN' ? 'admin-dashboard' : 'lecturer-dashboard' })
  } catch (err) {
    const status = err.response?.status
    if (status === 401)      errorMessage.value = 'Invalid email or password.'
    else if (status === 403) errorMessage.value = 'Your account has not been activated yet. Check your invite link.'
    else                     errorMessage.value = 'Something went wrong. Please try again.'
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.auth-page {
  min-height: 100vh;
  display: flex;
  background: var(--bg);
}

/* ── Brand panel ──────────────────────────── */
.brand-panel {
  flex: 0 0 440px;
  background: linear-gradient(160deg, #1e1b4b 0%, #312e81 50%, #4f46e5 100%);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 3rem 2.5rem;
}

.brand-inner {
  max-width: 320px;
}

.brand-logo {
  width: 52px;
  height: 52px;
  background: rgba(255,255,255,0.12);
  border-radius: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 1.25rem;
  border: 1px solid rgba(255,255,255,0.15);
}

.brand-title {
  font-size: 1.5rem;
  font-weight: 700;
  color: #fff;
  margin: 0 0 0.5rem;
  letter-spacing: -0.02em;
}

.brand-tagline {
  font-size: 0.9375rem;
  color: rgba(255,255,255,0.65);
  margin: 0 0 2rem;
  line-height: 1.6;
}

.feature-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 0.75rem;
}

.feature-item {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  font-size: 0.875rem;
  color: rgba(255,255,255,0.8);
}

.feature-item :deep(svg) { flex-shrink: 0; color: #a5b4fc; }

/* ── Form panel ───────────────────────────── */
.form-panel {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 2rem;
}

.form-inner {
  width: 100%;
  max-width: 380px;
}

.form-header {
  margin-bottom: 2rem;
}

.form-header h2 {
  font-size: 1.5rem;
  font-weight: 700;
  color: var(--text);
  margin: 0 0 0.375rem;
  letter-spacing: -0.02em;
}

.form-header p {
  font-size: var(--text-sm);
  color: var(--text-secondary);
  margin: 0;
}

/* ── Responsive ───────────────────────────── */
@media (max-width: 768px) {
  .brand-panel { display: none; }
  .form-panel  { padding: 1.5rem; }
}
</style>
