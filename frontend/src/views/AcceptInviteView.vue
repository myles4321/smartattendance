<template>
  <div class="invite-page">
    <!-- Loading while validating the token -->
    <div v-if="tokenLoading" class="invite-card center">
      <div class="loading-spinner"></div>
      <p class="loading-text">Validating invite link…</p>
    </div>

    <!-- Invalid / expired token -->
    <div v-else-if="tokenError" class="invite-card center">
      <div class="error-icon">✕</div>
      <h1>Invalid invite link</h1>
      <p>This invite link is invalid or has expired. Please ask your administrator for a new one.</p>
    </div>

    <!-- Valid token — show set-password form -->
    <div v-else class="invite-card">
      <div class="invite-header">
        <h1>Welcome, {{ lecturerInfo.name }}</h1>
        <p>Set a password to activate your SmartAttendance account ({{ lecturerInfo.email }}).</p>
      </div>

      <form @submit.prevent="handleAccept" novalidate>
        <div class="field">
          <label for="password">Password</label>
          <input
            id="password"
            v-model="form.password"
            type="password"
            placeholder="At least 8 characters"
            autocomplete="new-password"
            :disabled="submitting"
            required
          />
        </div>

        <div class="field">
          <label for="confirm">Confirm password</label>
          <input
            id="confirm"
            v-model="form.confirm"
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

        <div v-if="submitError" class="error-message" role="alert">{{ submitError }}</div>

        <button
          type="submit"
          class="submit-button"
          :disabled="submitting || !canSubmit"
        >
          <span v-if="submitting" class="spinner" aria-hidden="true"></span>
          <span>{{ submitting ? 'Activating…' : 'Set Password & Sign In' }}</span>
        </button>
      </form>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth.js'
import api from '../services/api.js'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

const token = route.params.token

const tokenLoading = ref(true)
const tokenError = ref(false)
const lecturerInfo = ref({ name: '', email: '' })

const form = ref({ password: '', confirm: '' })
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
  submitting.value = true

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
      : 'Could not activate your account. The link may have expired — request a new one.'
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.invite-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f5f7fa;
  padding: 1rem;
}

.invite-card {
  background: #fff;
  border-radius: 10px;
  box-shadow: 0 2px 16px rgba(0, 0, 0, 0.1);
  padding: 2.5rem 2rem;
  width: 100%;
  max-width: 420px;
}

.invite-card.center {
  text-align: center;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 0.75rem;
}

/* Loading state */
.loading-spinner {
  width: 36px;
  height: 36px;
  border: 3px solid #e5e7eb;
  border-top-color: #4f46e5;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}

.loading-text {
  color: #6b7280;
  font-size: 0.9rem;
  margin: 0;
}

/* Error state */
.error-icon {
  width: 48px;
  height: 48px;
  border-radius: 50%;
  background: #fee2e2;
  color: #dc2626;
  font-size: 1.4rem;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
}

.invite-card.center h1 {
  font-size: 1.2rem;
  font-weight: 600;
  color: #111827;
  margin: 0;
}

.invite-card.center p {
  font-size: 0.875rem;
  color: #6b7280;
  margin: 0;
  max-width: 300px;
}

/* Form */
.invite-header {
  margin-bottom: 1.75rem;
}

.invite-header h1 {
  font-size: 1.4rem;
  font-weight: 600;
  color: #111827;
  margin: 0 0 0.4rem;
}

.invite-header p {
  font-size: 0.875rem;
  color: #6b7280;
  margin: 0;
}

.field {
  margin-bottom: 1.1rem;
}

.field label {
  display: block;
  font-size: 0.83rem;
  font-weight: 500;
  color: #374151;
  margin-bottom: 0.35rem;
}

.field input {
  width: 100%;
  padding: 0.6rem 0.8rem;
  border: 1px solid #d1d5db;
  border-radius: 6px;
  font-size: 0.95rem;
  color: #111827;
  box-sizing: border-box;
  transition: border-color 0.15s;
}

.field input:focus {
  outline: none;
  border-color: #4f46e5;
  box-shadow: 0 0 0 3px rgba(79, 70, 229, 0.1);
}

.field input:disabled {
  background: #f9fafb;
  cursor: not-allowed;
}

.field-error {
  display: block;
  font-size: 0.8rem;
  color: #dc2626;
  margin-top: 0.3rem;
}

.error-message {
  background: #fef2f2;
  border: 1px solid #fecaca;
  color: #b91c1c;
  border-radius: 6px;
  padding: 0.6rem 0.8rem;
  font-size: 0.875rem;
  margin-bottom: 1rem;
}

.submit-button {
  width: 100%;
  padding: 0.7rem;
  background: #4f46e5;
  color: #fff;
  border: none;
  border-radius: 6px;
  font-size: 0.95rem;
  font-weight: 500;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 0.5rem;
  transition: background 0.15s;
}

.submit-button:hover:not(:disabled) { background: #4338ca; }

.submit-button:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.spinner {
  width: 16px;
  height: 16px;
  border: 2px solid rgba(255, 255, 255, 0.4);
  border-top-color: #fff;
  border-radius: 50%;
  animation: spin 0.7s linear infinite;
  display: inline-block;
}

@keyframes spin { to { transform: rotate(360deg); } }
</style>
