<template>
  <div class="page-content">
    <div class="page-hdr">
      <div>
        <h1 class="page-title">Lecturers</h1>
        <p class="page-subtitle">Invite new lecturers and manage existing accounts</p>
      </div>
      <button class="btn btn-primary" @click="showModal = true">
        <UserPlus :size="15" />
        Invite Lecturer
      </button>
    </div>

    <div class="card">
      <div v-if="lecturersLoading" style="padding: 1.5rem; display: flex; flex-direction: column; gap: 0.75rem;">
        <div v-for="n in 4" :key="n" class="skeleton" style="height: 44px;" />
      </div>

      <div v-else-if="lecturersError" class="card-body">
        <div class="alert alert-error">
          Could not load lecturers.
          <button class="btn btn-sm btn-danger-soft" style="margin-left: auto;" @click="fetchLecturers">Retry</button>
        </div>
      </div>

      <div v-else-if="lecturers.length === 0" class="empty-state">
        <Users :size="36" class="empty-state-icon" />
        <p class="empty-state-title">No lecturers yet</p>
        <p class="empty-state-body">Invite the first lecturer using the button above.</p>
      </div>

      <div v-else class="table-wrap">
        <table class="data-table">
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
              <td style="font-weight: 500;">{{ lecturer.name }}</td>
              <td style="color: var(--text-secondary);">{{ lecturer.email }}</td>
              <td>
                <span v-if="lecturer.courseName" style="display: flex; align-items: center; gap: 0.375rem;">
                  <span class="badge badge-primary">{{ lecturer.courseCode }}</span>
                  <span style="color: var(--text-secondary); font-size: var(--text-sm);">{{ lecturer.courseName }}</span>
                </span>
                <span v-else style="color: var(--text-muted);">—</span>
              </td>
              <td>
                <span class="badge" :class="lecturer.status === 'ACTIVE' ? 'badge-success' : 'badge-warning'">
                  {{ lecturer.status === 'ACTIVE' ? 'Active' : 'Invited' }}
                </span>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <div v-if="inviteUrl" class="invite-result">
      <div style="display: flex; align-items: center; gap: 0.5rem; margin-bottom: 0.625rem;">
        <CheckCircle2 :size="16" color="var(--success)" />
        <span style="font-size: var(--text-sm); font-weight: 600; color: var(--success-text);">Invite link created — share this with the lecturer</span>
      </div>
      <div class="invite-link-row">
        <code class="invite-link-code">{{ inviteUrl }}</code>
        <button class="btn btn-sm" :class="copied ? 'btn-success-soft' : 'btn-secondary'" @click="copyInviteLink">
          <Check v-if="copied" :size="13" />
          <Copy v-else :size="13" />
          {{ copied ? 'Copied!' : 'Copy link' }}
        </button>
      </div>
    </div>
  </div>

  <div v-if="showModal" class="modal-overlay" @click.self="closeModal">
    <div class="modal" role="dialog" aria-modal="true" aria-labelledby="invite-modal-title">
      <div class="modal-header">
        <h2 class="modal-title" id="invite-modal-title">Invite Lecturer</h2>
        <button class="btn btn-icon btn-ghost" @click="closeModal" aria-label="Close">
          <X :size="18" />
        </button>
      </div>

      <form @submit.prevent="handleInvite" novalidate>
        <div class="modal-body" style="display: flex; flex-direction: column; gap: 1rem;">
          <div class="form-field">
            <label class="form-label" for="inv-name">Full name</label>
            <input
              id="inv-name"
              v-model="form.name"
              class="form-input"
              type="text"
              placeholder="Dr. Jane Smith"
              :disabled="submitting"
              required
            />
          </div>

          <div class="form-field">
            <label class="form-label" for="inv-email">Email address</label>
            <input
              id="inv-email"
              v-model="form.email"
              class="form-input"
              type="email"
              placeholder="jane.smith@stfx.ca"
              autocomplete="off"
              :disabled="submitting"
              required
            />
          </div>

          <div class="form-field">
            <label class="form-label" for="inv-course">Assign to course</label>
            <select
              v-if="!coursesError"
              id="inv-course"
              v-model="form.courseId"
              class="form-select"
              :disabled="submitting || coursesLoading"
              required
            >
              <option value="" disabled>{{ coursesLoading ? 'Loading courses…' : 'Select a course' }}</option>
              <option v-for="course in courses" :key="course.id" :value="course.id">
                {{ course.courseCode }} — {{ course.name }}
              </option>
            </select>
            <p v-else class="form-error">
              Could not load courses.
              <button type="button" class="btn btn-sm btn-ghost" style="padding: 0; color: var(--primary);" @click="fetchCourses">Retry</button>
            </p>
          </div>

          <div v-if="formError" class="alert alert-error">{{ formError }}</div>
        </div>

        <div class="modal-footer">
          <button type="button" class="btn btn-secondary" @click="closeModal">Cancel</button>
          <button type="submit" class="btn btn-primary" :disabled="submitting || !isFormValid">
            <span v-if="submitting" class="spinner" aria-hidden="true"></span>
            <span>{{ submitting ? 'Sending…' : 'Send Invite' }}</span>
          </button>
        </div>
      </form>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import api from '../../services/api.js'
import { UserPlus, Users, CheckCircle2, Copy, Check, X } from 'lucide-vue-next'

const showModal  = ref(false)
const form       = ref({ name: '', email: '', courseId: '' })
const submitting = ref(false)
const formError  = ref('')
const inviteUrl  = ref('')
const copied     = ref(false)

const courses       = ref([])
const coursesLoading = ref(true)
const coursesError   = ref(false)

const lecturers        = ref([])
const lecturersLoading = ref(true)
const lecturersError   = ref(false)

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
  lecturersError.value   = false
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
  copied.value    = false
  submitting.value = true
  try {
    const { data } = await api.post('/admin/lecturers/invite', {
      name:     form.value.name.trim(),
      email:    form.value.email.trim(),
      courseId: form.value.courseId,
    })
    inviteUrl.value = data.inviteUrl
    form.value = { name: '', email: '', courseId: '' }
    closeModal()
    await fetchLecturers()
  } catch (err) {
    const status = err.response?.status
    if (status === 409)      formError.value = 'A lecturer with this email already exists.'
    else if (status === 404) formError.value = 'Selected course not found.'
    else if (status === 400) formError.value = 'Please check your inputs — enter a valid name and email.'
    else                     formError.value = 'Something went wrong. Please try again.'
  } finally {
    submitting.value = false
  }
}

async function copyInviteLink() {
  await navigator.clipboard.writeText(inviteUrl.value)
  copied.value = true
  setTimeout(() => { copied.value = false }, 2500)
}

function closeModal() {
  showModal.value  = false
  formError.value  = ''
  form.value = { name: '', email: '', courseId: '' }
}

onMounted(() => {
  fetchCourses()
  fetchLecturers()
})
</script>

<style scoped>
.invite-result {
  margin-top: 1rem;
  padding: 1rem 1.25rem;
  background: var(--success-bg);
  border: 1px solid var(--success-border);
  border-radius: var(--radius-lg);
}

.invite-link-row {
  display: flex;
  align-items: center;
  gap: 0.75rem;
  flex-wrap: wrap;
}

.invite-link-code {
  font-family: var(--font-mono);
  font-size: 0.8125rem;
  background: var(--surface);
  color: var(--text);
  padding: 0.375rem 0.625rem;
  border-radius: var(--radius-sm);
  border: 1px solid var(--success-border);
  word-break: break-all;
  flex: 1;
}
</style>
