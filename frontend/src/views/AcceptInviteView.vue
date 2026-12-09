<template>
  <div class="invite-page">
    <div class="invite-brand" aria-hidden="true">
      <div class="brand-inner">
        <div class="brand-logo">
          <GraduationCap :size="28" color="#fff" />
        </div>
        <h1 class="brand-name">SmartAttendance</h1>
        <p class="brand-tagline">You've been invited to join as a lecturer. Set up your account to get started.</p>
      </div>
    </div>

    <div class="invite-form-panel">
      <div class="invite-card">

        <template v-if="tokenLoading">
          <div class="state-center">
            <div class="spin-md"></div>
            <p class="state-msg">Validating invite link…</p>
          </div>
        </template>

        <template v-else-if="tokenError">
          <div class="state-center">
            <div class="state-icon error-icon">
              <XCircle :size="26" />
            </div>
            <h2 class="state-title">Invalid invite link</h2>
            <p class="state-body">
              This link is invalid or has already been used. Ask your administrator to send a new invite.
            </p>
          </div>
        </template>

        <template v-else>
          <div class="invite-heading">
            <span class="invite-pill">Lecturer Invite</span>
            <h2 class="invite-title">Welcome, {{ lecturerInfo.name }}</h2>
            <p class="invite-subtitle">Create a password for <strong>{{ lecturerInfo.email }}</strong></p>
          </div>

          <form @submit.prevent="handleAccept" novalidate>
            <div class="form-field">
              <label class="form-label" for="password">Password</label>
              <input
                id="password"
                v-model="form.password"
                class="form-input"
                type="password"
                placeholder="At least 8 characters"
                autocomplete="new-password"
                :disabled="submitting"
                required
              />
            </div>

            <div class="form-field">
              <label class="form-label" for="confirm">Confirm password</label>
              <input
                id="confirm"
                v-model="form.confirm"
                class="form-input"
                :class="{ 'input-error': form.confirm && !passwordsMatch }"
                type="password"
                placeholder="Repeat your password"
                autocomplete="new-password"
                :disabled="submitting"
                required
              />
              <span v-if="form.confirm && !passwordsMatch" class="field-error">
                Passwords do not match.
              </span>
            </div>

            <div v-if="submitError" class="alert alert-error" role="alert" style="margin-bottom: 1rem;">
              {{ submitError }}
            </div>

            <button
              type="submit"
              class="btn btn-primary btn-full"
              :disabled="submitting || !canSubmit"
            >
              <span v-if="submitting" class="spinner" aria-hidden="true"></span>
              {{ submitting ? 'Activating…' : 'Set Password & Sign In' }}
            </button>
          </form>
        </template>

      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth.js'
import api from '../services/api.js'
import { GraduationCap, XCircle } from 'lucide-vue-next'

const route     = useRoute()
const router    = useRouter()
const authStore = useAuthStore()

const token = route.params.token

const tokenLoading  = ref(true)
const tokenError    = ref(false)
const lecturerInfo  = ref({ name: '', email: '' })

const form       = ref({ password: '', confirm: '' })
const submitting = ref(false)
const submitError = ref('')

const passwordsMatch = computed(() => form.value.password === form.value.confirm)
const canSubmit = computed(() =>
  form.value.password.length >= 8 &&
  form.value.confirm.length > 0 &&
  passwordsMatch.value
)

onMounted(async () => {
  try {
    const { data } = await api.get(`/auth/invite/${token}`)
    lecturerInfo.value = data
  } catch {
    tokenError.value = true
  } finally {
    tokenLoading.value = false
  }
})

async function handleAccept() {
  submitError.value = ''
  submitting.value  = true
  try {
    const { data } = await api.post(`/auth/invite/${token}/accept`, {
      password: form.value.password,
    })
    authStore.setAuth(data.token, data.role, data.name)
    router.push({ name: 'lecturer-dashboard' })
  } catch (err) {
    const message = err.response?.data?.message || err.response?.data
    submitError.value = typeof message === 'string'
      ? message
      : 'Could not activate your account. The link may have expired - ask your administrator for a new one.'
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
/* ── Page layout ──────────────────────────────── */
.invite-page {
  min-height: 100vh;
  display: flex;
}

/* ── Brand panel ──────────────────────────────── */
.invite-brand {
  display: none;
  flex-direction: column;
  justify-content: center;
  padding: 3rem;
  width: 38%;
  background: linear-gradient(160deg, #1e1b4b 0%, #312e81 50%, #4338ca 100%);
  flex-shrink: 0;
}

@media (min-width: 768px) {
  .invite-brand { display: flex; }
}

.brand-inner {
  max-width: 280px;
}

.brand-logo {
  width: 52px;
  height: 52px;
  background: rgba(255,255,255,0.15);
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 1.25rem;
}

.brand-name {
  font-size: 1.375rem;
  font-weight: 700;
  color: #fff;
  margin: 0 0 0.75rem;
  letter-spacing: -0.02em;
}

.brand-tagline {
  font-size: 0.875rem;
  color: rgba(255,255,255,0.7);
  line-height: 1.65;
  margin: 0;
}

/* ── Form panel ───────────────────────────────── */
.invite-form-panel {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 2rem 1rem;
  background: var(--bg);
}

.invite-card {
  width: 100%;
  max-width: 400px;
}

/* ── Loading / error states ───────────────────── */
.state-center {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  gap: 0.75rem;
  padding: 1rem 0;
}

.state-icon {
  width: 60px;
  height: 60px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  border: 1px solid;
  margin-bottom: 0.25rem;
}
.error-icon { background: var(--error-bg); color: var(--error); border-color: var(--error-border); }

.state-title {
  font-size: 1.125rem;
  font-weight: 700;
  color: var(--text);
  margin: 0;
  letter-spacing: -0.01em;
}

.state-body {
  font-size: var(--text-sm);
  color: var(--text-secondary);
  line-height: 1.6;
  margin: 0;
  max-width: 300px;
}

.state-msg {
  font-size: var(--text-sm);
  color: var(--text-secondary);
  margin: 0;
}

.spin-md {
  width: 32px;
  height: 32px;
  border: 3px solid var(--border);
  border-top-color: var(--primary);
  border-radius: 50%;
  animation: spin 0.75s linear infinite;
}
@keyframes spin { to { transform: rotate(360deg); } }

/* ── Invite heading ───────────────────────────── */
.invite-pill {
  display: inline-block;
  background: var(--primary-surface);
  color: var(--primary);
  font-size: 0.75rem;
  font-weight: 600;
  padding: 0.25rem 0.75rem;
  border-radius: var(--radius-full);
  border: 1px solid var(--primary-border);
  margin-bottom: 1rem;
}

.invite-heading {
  margin-bottom: 1.75rem;
}

.invite-title {
  font-size: 1.5rem;
  font-weight: 700;
  color: var(--text);
  margin: 0 0 0.375rem;
  letter-spacing: -0.02em;
}

.invite-subtitle {
  font-size: var(--text-sm);
  color: var(--text-secondary);
  margin: 0;
  line-height: 1.5;
}

.invite-subtitle strong {
  color: var(--text);
  font-weight: 500;
}

/* ── Input error state ────────────────────────── */
.input-error {
  border-color: var(--error) !important;
}
.input-error:focus {
  box-shadow: 0 0 0 3px var(--error-bg) !important;
}

.field-error {
  display: block;
  font-size: 0.75rem;
  color: var(--error);
  margin-top: 0.25rem;
}
</style>
