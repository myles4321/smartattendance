<template>
  <div class="page-content">
    <div class="page-hdr">
      <div>
        <h1 class="page-title">Courses</h1>
        <p class="page-subtitle">All courses in the system</p>
      </div>
      <button class="btn btn-primary" @click="showModal = true">
        <Plus :size="15" />
        Add Course
      </button>
    </div>

    <div v-if="loading" style="display: flex; flex-direction: column; gap: 0.75rem;">
      <div v-for="n in 3" :key="n" class="skeleton" style="height: 44px;" />
    </div>

    <div v-else-if="error" class="alert alert-error">
      Could not load courses.
      <button class="btn btn-sm btn-danger-soft" style="margin-left: auto;" @click="fetchCourses">Retry</button>
    </div>

    <div v-else-if="courses.length === 0" class="card card-padded" style="text-align: center; padding: 3rem;">
      <BookOpen :size="36" style="color: var(--text-muted); margin-bottom: 0.75rem;" />
      <p style="font-weight: 600; margin: 0 0 0.375rem; color: var(--text);">No courses yet</p>
      <p style="font-size: var(--text-sm); color: var(--text-secondary); margin: 0 0 1.5rem;">
        Add a course so lecturers can be assigned and sessions can be created.
      </p>
      <button class="btn btn-primary" @click="showModal = true">
        <Plus :size="15" />
        Add First Course
      </button>
    </div>

    <div v-else class="card">
      <div class="table-wrap">
        <table class="data-table">
          <thead>
            <tr>
              <th>Course Name</th>
              <th>Code</th>
              <th>Students</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="course in courses" :key="course.id">
              <td style="font-weight: 500;">{{ course.name }}</td>
              <td><span class="badge badge-primary mono">{{ course.courseCode }}</span></td>
              <td style="color: var(--text-secondary);">{{ course.studentCount ?? '—' }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>
  </div>

  <div v-if="showModal" class="modal-overlay" @click.self="closeModal">
    <div class="modal" role="dialog" aria-modal="true" aria-labelledby="course-modal-title">
      <div class="modal-header">
        <h2 class="modal-title" id="course-modal-title">Add Course</h2>
        <button class="btn btn-icon btn-ghost" @click="closeModal" aria-label="Close">
          <X :size="18" />
        </button>
      </div>
      <div class="modal-body">
        <div class="form-field">
          <label class="form-label" for="courseName">Course name</label>
          <input
            id="courseName"
            v-model="form.name"
            class="form-input"
            type="text"
            placeholder="e.g. Software Engineering"
            :disabled="submitting"
          />
        </div>
        <div class="form-field">
          <label class="form-label" for="courseCode">Course code</label>
          <input
            id="courseCode"
            v-model="form.courseCode"
            class="form-input"
            type="text"
            placeholder="e.g. CSCI-401"
            :disabled="submitting"
            style="text-transform: uppercase;"
          />
        </div>
        <div v-if="formError" class="alert alert-error" style="margin-top: 0.75rem;">{{ formError }}</div>
      </div>
      <div class="modal-footer">
        <button class="btn btn-secondary" @click="closeModal">Cancel</button>
        <button
          class="btn btn-primary"
          :disabled="submitting || !form.name.trim() || !form.courseCode.trim()"
          @click="submitCourse"
        >
          <span v-if="submitting" class="spinner" aria-hidden="true"></span>
          {{ submitting ? 'Creating…' : 'Create Course' }}
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '../../services/api.js'
import { BookOpen, Plus, X } from 'lucide-vue-next'

const courses = ref([])
const loading = ref(true)
const error   = ref(false)

const showModal  = ref(false)
const submitting = ref(false)
const formError  = ref('')
const form = ref({ name: '', courseCode: '' })

async function fetchCourses() {
  loading.value = true
  error.value   = false
  try {
    const { data } = await api.get('/admin/courses')
    courses.value = data
  } catch {
    error.value = true
  } finally {
    loading.value = false
  }
}

function closeModal() {
  showModal.value  = false
  formError.value  = ''
  form.value       = { name: '', courseCode: '' }
}

async function submitCourse() {
  submitting.value = true
  formError.value  = ''
  try {
    const { data } = await api.post('/admin/courses', {
      name:       form.value.name.trim(),
      courseCode: form.value.courseCode.trim().toUpperCase(),
    })
    courses.value.push(data)
    closeModal()
  } catch (err) {
    formError.value = err.response?.status === 409
      ? 'A course with that code already exists.'
      : 'Failed to create course. Please try again.'
  } finally {
    submitting.value = false
  }
}

onMounted(fetchCourses)
</script>

<style scoped>
.mono { font-family: 'Courier New', monospace; font-size: 0.75rem; }
</style>
