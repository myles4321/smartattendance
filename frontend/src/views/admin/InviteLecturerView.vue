<template>
  <div class="page">
    <header class="page-header">
      <div class="header-content">
        <div>
          <h1>Manage Lecturers</h1>
          <p class="subtitle">Invite new lecturers and view existing ones</p>
        </div>
        <div class="header-actions">
          <router-link :to="{ name: 'admin-dashboard' }" class="back-link">← Dashboard</router-link>
          <button class="logout-button" @click="logout">Sign out</button>
        </div>
      </div>
    </header>

    <main class="page-main">
      <!-- Invite form -->
      <section class="card">
        <h2>Invite a Lecturer</h2>

        <form @submit.prevent="handleInvite" novalidate class="invite-form">
          <div class="field-row">
            <div class="field">
              <label for="name">Full name</label>
              <input
                id="name"
                v-model="form.name"
                type="text"
                placeholder="Dr. Jane Smith"
                :disabled="submitting"
                required
              />
            </div>

            <div class="field">
              <label for="email">Email address</label>
              <input
                id="email"
                v-model="form.email"
                type="email"
                placeholder="jane.smith@university.edu"
                autocomplete="off"
                :disabled="submitting"
                required
              />
            </div>

            <div class="field">
              <label for="course">Course</label>
              <select
                v-if="!coursesError"
                id="course"
                v-model="form.courseId"
                :disabled="submitting || coursesLoading"
                required
              >
                <option value="" disabled>{{ coursesLoading ? 'Loading…' : 'Select a course' }}</option>
                <option v-for="course in courses" :key="course.id" :value="course.id">
                  {{ course.courseCode }} — {{ course.name }}
                </option>
              </select>
              <p v-else class="field-load-error">
                Could not load courses.
                <button type="button" class="inline-retry" @click="fetchCourses">Retry</button>
              </p>
            </div>
          </div>

          <div v-if="formError" class="error-message" role="alert">{{ formError }}</div>

          <button type="submit" class="submit-button" :disabled="submitting || !isFormValid">
            <span v-if="submitting" class="spinner" aria-hidden="true"></span>
            <span>{{ submitting ? 'Sending…' : 'Send Invite' }}</span>
          </button>
        </form>

        <!-- Invite link result -->
        <div v-if="inviteUrl" class="invite-result">
          <p class="invite-result-label">Invite link created — share this with the lecturer:</p>
          <div class="invite-link-row">
            <code class="invite-link">{{ inviteUrl }}</code>
            <button class="copy-button" @click="copyInviteLink">
              {{ copied ? 'Copied!' : 'Copy' }}
            </button>
          </div>
        </div>
      </section>

      <!-- Lecturers table -->
      <section class="card">
        <h2>All Lecturers</h2>

        <div v-if="lecturersLoading" class="table-skeleton">
          <div v-for="n in 3" :key="n" class="skeleton-row"></div>
        </div>

        <div v-else-if="lecturersError" class="error-message">
          Could not load lecturers.
          <button class="retry-link" @click="fetchLecturers">Try again</button>
        </div>

        <div v-else-if="lecturers.length === 0" class="empty-state">
          No lecturers yet — invite the first one above.
        </div>

        <table v-else class="lecturers-table">
          <thead>
            <tr>
              <th>Name</th>
              <th>Email</th>
              <th>Course</th>
              <th>Status</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="lecturer in lecturers" :key="lecturer.id">
              <td>{{ lecturer.name }}</td>
              <td class="email-cell">{{ lecturer.email }}</td>
              <td>
                <span v-if="lecturer.courseName">
                  <span class="course-code">{{ lecturer.courseCode }}</span>
                  {{ lecturer.courseName }}
                </span>
                <span v-else class="no-course">—</span>
              </td>
              <td>
                <span class="badge" :class="lecturer.status === 'ACTIVE' ? 'badge-green' : 'badge-yellow'">
                  {{ lecturer.status === 'ACTIVE' ? 'Active' : 'Invited' }}
                </span>
              </td>
            </tr>
          </tbody>
        </table>
      </section>
    </main>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '../../stores/auth.js'
import api from '../../services/api.js'

const router = useRouter()
const authStore = useAuthStore()

const form = ref({ name: '', email: '', courseId: '' })
const submitting = ref(false)
const formError = ref('')
const inviteUrl = ref('')
const copied = ref(false)

const courses = ref([])
const coursesLoading = ref(true)
const coursesError = ref(false)

const lecturers = ref([])
const lecturersLoading = ref(true)
const lecturersError = ref(false)

const isFormValid = computed(() =>
  form.value.name.trim() && form.value.email.trim() && form.value.courseId && !coursesError.value
)

async function fetchCourses() {
  coursesError.value = false
  try {
    const { data } = await api.get('/admin/courses')
    courses.value = data
  } catch {
    coursesError.value = true
  } finally {
    coursesLoading.value = false
  }
}

async function fetchLecturers() {
  lecturersLoading.value = true
  lecturersError.value = false
  try {
    const { data } = await api.get('/admin/lecturers')
    lecturers.value = data
  } catch {
    lecturersError.value = true
  } finally {
    lecturersLoading.value = false
  }
}

async function handleInvite() {
  formError.value = ''
  inviteUrl.value = ''
  copied.value = false
  submitting.value = true

  try {
    const { data } = await api.post('/admin/lecturers/invite', {
      name: form.value.name.trim(),
      email: form.value.email.trim(),
      courseId: form.value.courseId,
    })

    inviteUrl.value = data.inviteUrl
    form.value = { name: '', email: '', courseId: '' }
    await fetchLecturers()
  } catch (err) {
    const status = err.response?.status
    if (status === 409) {
      formError.value = 'A lecturer with this email already exists.'
    } else if (status === 404) {
      formError.value = 'Selected course not found.'
    } else if (status === 400) {
      formError.value = 'Please check your inputs — enter a valid name and email address.'
    } else {
      formError.value = 'Something went wrong. Please try again.'
    }
  } finally {
    submitting.value = false
  }
}

async function copyInviteLink() {
  await navigator.clipboard.writeText(inviteUrl.value)
  copied.value = true
  setTimeout(() => { copied.value = false }, 2000)
}

function logout() {
  authStore.clearAuth()
  router.push({ name: 'login' })
}

onMounted(() => {
  fetchCourses()
  fetchLecturers()
})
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
  align-items: center;
  justify-content: space-between;
}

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

.header-actions {
  display: flex;
  align-items: center;
  gap: 0.75rem;
}

.back-link {
  color: rgba(255, 255, 255, 0.85);
  text-decoration: none;
  font-size: 0.875rem;
}

.back-link:hover {
  color: #fff;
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
}

.logout-button:hover {
  background: rgba(255, 255, 255, 0.25);
}

.page-main {
  max-width: 960px;
  margin: 2rem auto;
  padding: 0 2rem;
  display: flex;
  flex-direction: column;
  gap: 1.5rem;
}

.card {
  background: #fff;
  border-radius: 10px;
  box-shadow: 0 1px 6px rgba(0, 0, 0, 0.07);
  padding: 1.75rem;
}

.card h2 {
  font-size: 1.05rem;
  font-weight: 600;
  color: #111827;
  margin: 0 0 1.25rem;
}

/* Form */
.invite-form {
  display: flex;
  flex-direction: column;
  gap: 1rem;
}

.field-row {
  display: grid;
  grid-template-columns: 1fr 1fr 1fr;
  gap: 1rem;
}

@media (max-width: 700px) {
  .field-row { grid-template-columns: 1fr; }
}

.field {
  display: flex;
  flex-direction: column;
  gap: 0.35rem;
}

.field label {
  font-size: 0.83rem;
  font-weight: 500;
  color: #374151;
}

.field input,
.field select {
  padding: 0.55rem 0.75rem;
  border: 1px solid #d1d5db;
  border-radius: 6px;
  font-size: 0.925rem;
  color: #111827;
  background: #fff;
  box-sizing: border-box;
  transition: border-color 0.15s;
}

.field input:focus,
.field select:focus {
  outline: none;
  border-color: #4f46e5;
  box-shadow: 0 0 0 3px rgba(79, 70, 229, 0.1);
}

.field input:disabled,
.field select:disabled {
  background: #f9fafb;
  cursor: not-allowed;
}

.submit-button {
  align-self: flex-start;
  padding: 0.6rem 1.4rem;
  background: #4f46e5;
  color: #fff;
  border: none;
  border-radius: 6px;
  font-size: 0.9rem;
  font-weight: 500;
  cursor: pointer;
  display: flex;
  align-items: center;
  gap: 0.5rem;
  transition: background 0.15s;
}

.submit-button:hover:not(:disabled) {
  background: #4338ca;
}

.submit-button:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

/* Invite result */
.invite-result {
  margin-top: 1.25rem;
  padding: 1rem 1.25rem;
  background: #f0fdf4;
  border: 1px solid #bbf7d0;
  border-radius: 8px;
}

.invite-result-label {
  font-size: 0.875rem;
  color: #166534;
  font-weight: 500;
  margin: 0 0 0.6rem;
}

.invite-link-row {
  display: flex;
  align-items: center;
  gap: 0.75rem;
  flex-wrap: wrap;
}

.invite-link {
  font-size: 0.8rem;
  background: #dcfce7;
  color: #15803d;
  padding: 0.35rem 0.6rem;
  border-radius: 4px;
  word-break: break-all;
  flex: 1;
}

.copy-button {
  padding: 0.4rem 0.9rem;
  background: #16a34a;
  color: #fff;
  border: none;
  border-radius: 5px;
  font-size: 0.85rem;
  font-weight: 500;
  cursor: pointer;
  white-space: nowrap;
  transition: background 0.15s;
}

.copy-button:hover {
  background: #15803d;
}

/* Error */
.error-message {
  background: #fef2f2;
  border: 1px solid #fecaca;
  color: #b91c1c;
  border-radius: 6px;
  padding: 0.6rem 0.8rem;
  font-size: 0.875rem;
  display: flex;
  align-items: center;
  gap: 0.75rem;
}

.retry-link {
  background: none;
  border: 1px solid #b91c1c;
  color: #b91c1c;
  padding: 0.2rem 0.6rem;
  border-radius: 4px;
  font-size: 0.8rem;
  cursor: pointer;
}

.retry-link:hover { background: #fecaca; }

/* Table */
.lecturers-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 0.9rem;
}

.lecturers-table th {
  text-align: left;
  font-size: 0.78rem;
  font-weight: 600;
  color: #6b7280;
  text-transform: uppercase;
  letter-spacing: 0.04em;
  padding: 0 0.75rem 0.75rem;
  border-bottom: 1px solid #e5e7eb;
}

.lecturers-table td {
  padding: 0.9rem 0.75rem;
  border-bottom: 1px solid #f3f4f6;
  color: #111827;
}

.lecturers-table tr:last-child td {
  border-bottom: none;
}

.email-cell {
  color: #6b7280;
  font-size: 0.875rem;
}

.course-code {
  display: inline-block;
  background: #ede9fe;
  color: #6d28d9;
  font-size: 0.75rem;
  font-weight: 600;
  padding: 0.1rem 0.4rem;
  border-radius: 3px;
  margin-right: 0.35rem;
}

.no-course { color: #9ca3af; }

.field-load-error {
  font-size: 0.83rem;
  color: #b91c1c;
  margin: 0.2rem 0 0;
  display: flex;
  align-items: center;
  gap: 0.5rem;
}

.inline-retry {
  background: none;
  border: none;
  color: #4f46e5;
  font-size: 0.83rem;
  font-weight: 500;
  cursor: pointer;
  padding: 0;
  text-decoration: underline;
}

.badge {
  display: inline-block;
  padding: 0.2rem 0.6rem;
  border-radius: 999px;
  font-size: 0.75rem;
  font-weight: 600;
}

.badge-green { background: #dcfce7; color: #15803d; }
.badge-yellow { background: #fef9c3; color: #854d0e; }

/* Skeleton */
.table-skeleton { display: flex; flex-direction: column; gap: 0.75rem; padding-top: 0.5rem; }

.skeleton-row {
  height: 44px;
  border-radius: 6px;
  background: linear-gradient(90deg, #e5e7eb 25%, #f3f4f6 50%, #e5e7eb 75%);
  background-size: 200% 100%;
  animation: shimmer 1.4s infinite;
}

@keyframes shimmer {
  0% { background-position: 200% 0; }
  100% { background-position: -200% 0; }
}

/* Empty */
.empty-state {
  text-align: center;
  color: #9ca3af;
  font-size: 0.9rem;
  padding: 2rem;
}

/* Spinner */
.spinner {
  width: 14px;
  height: 14px;
  border: 2px solid rgba(255, 255, 255, 0.4);
  border-top-color: #fff;
  border-radius: 50%;
  animation: spin 0.7s linear infinite;
  display: inline-block;
}

@keyframes spin { to { transform: rotate(360deg); } }
</style>
