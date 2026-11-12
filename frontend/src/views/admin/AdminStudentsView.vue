<template>
  <div class="page-content">
    <div class="page-hdr">
      <div>
        <h1 class="page-title">Students</h1>
        <p class="page-subtitle">Registered students and face profiles</p>
      </div>
      <button class="btn btn-primary" @click="openModal">
        <UserPlus :size="15" />
        Add Student
      </button>
    </div>

    <div v-if="loading" style="display: flex; flex-direction: column; gap: 0.75rem;">
      <div v-for="n in 5" :key="n" class="skeleton" style="height: 44px;" />
    </div>

    <div v-else-if="error" class="alert alert-error">
      Could not load students.
      <button class="btn btn-sm btn-danger-soft" style="margin-left: auto;" @click="fetchStudents">Retry</button>
    </div>

    <div v-else-if="students.length === 0" class="card card-padded" style="text-align: center; padding: 3rem;">
      <Users :size="36" style="color: var(--text-muted); margin-bottom: 0.75rem;" />
      <p style="font-weight: 600; margin: 0 0 0.375rem; color: var(--text);">No students yet</p>
      <p style="font-size: var(--text-sm); color: var(--text-secondary); margin: 0 0 1.5rem;">
        Add students and upload their photos so face recognition works at check-in.
      </p>
      <button class="btn btn-primary" @click="openModal">
        <UserPlus :size="15" />
        Add First Student
      </button>
    </div>

    <div v-else class="card">
      <div class="table-wrap">
        <table class="data-table">
          <thead>
            <tr>
              <th>Name</th>
              <th>Student ID</th>
              <th>Course</th>
              <th>Face Profile</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="student in students" :key="student.id">
              <td style="font-weight: 500;">{{ student.name }}</td>
              <td class="mono-cell">{{ student.studentNumber }}</td>
              <td>
                <span class="badge badge-primary">{{ student.courseCode }}</span>
                <span style="font-size: var(--text-xs); color: var(--text-secondary); margin-left: 0.375rem;">{{ student.courseName }}</span>
              </td>
              <td>
                <span class="badge" :class="student.hasFaceProfile ? 'badge-success' : 'badge-neutral'">
                  {{ student.hasFaceProfile ? 'Enrolled' : 'No photo' }}
                </span>
              </td>
              <td>
                <button class="btn btn-sm btn-secondary" @click="openReupload(student)" title="Replace reference photo">
                  <Camera :size="13" />
                  Re-upload
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>
  </div>

  <div v-if="showModal" class="modal-overlay" @click.self="closeModal">
    <div class="modal" role="dialog" aria-modal="true" aria-labelledby="student-modal-title">
      <div class="modal-header">
        <h2 class="modal-title" id="student-modal-title">Register Student</h2>
        <button class="btn btn-icon btn-ghost" @click="closeModal" aria-label="Close">
          <X :size="18" />
        </button>
      </div>

      <div class="modal-body">
        <div class="form-field">
          <label class="form-label" for="sName">Full name</label>
          <input id="sName" v-model="form.name" class="form-input" type="text"
            placeholder="e.g. Jane Smith" :disabled="submitting" />
        </div>

        <div class="form-field">
          <label class="form-label" for="sEmail">Email <span class="optional-label">(optional)</span></label>
          <input id="sEmail" v-model="form.email" class="form-input" type="email"
            placeholder="student@stfx.ca" :disabled="submitting" />
        </div>

        <div class="form-field">
          <label class="form-label" for="sCourse">Enrol in course</label>
          <select id="sCourse" v-model="form.courseId" class="form-select" :disabled="submitting || coursesLoading">
            <option value="" disabled>{{ coursesLoading ? 'Loading…' : 'Select a course' }}</option>
            <option v-for="course in courses" :key="course.id" :value="course.id">
              {{ course.courseCode }} — {{ course.name }}
            </option>
          </select>
        </div>

        <div class="form-field">
          <label class="form-label">Reference photo</label>
          <div
            class="photo-drop"
            :class="{ 'photo-drop-active': dragOver, 'has-photo': photoPreview }"
            @click="photoInput.click()"
            @dragover.prevent="dragOver = true"
            @dragleave="dragOver = false"
            @drop.prevent="onDrop"
          >
            <template v-if="photoPreview">
              <img :src="photoPreview" alt="Preview" class="photo-preview" />
              <div class="photo-overlay">
                <Camera :size="20" />
                <span>Change photo</span>
              </div>
            </template>
            <template v-else>
              <Upload :size="24" class="drop-icon" />
              <p class="drop-text">Click or drag a photo here</p>
              <p class="drop-hint">JPEG or PNG — used for face recognition at check-in</p>
            </template>
          </div>
          <input
            ref="photoInput"
            type="file"
            accept="image/jpeg,image/png"
            style="display: none;"
            @change="onFileChange"
          />
        </div>

        <div v-if="formError" class="alert alert-error" style="margin-top: 0.75rem;">{{ formError }}</div>
      </div>

      <div class="modal-footer">
        <button class="btn btn-secondary" @click="closeModal">Cancel</button>
        <button class="btn btn-primary" :disabled="submitting || !canSubmit" @click="submitStudent">
          <span v-if="submitting" class="spinner" aria-hidden="true"></span>
          {{ submitting ? 'Registering…' : 'Register Student' }}
        </button>
      </div>
    </div>
  </div>
  <div v-if="reuploadTarget" class="modal-overlay" @click.self="closeReupload">
    <div class="modal" role="dialog" aria-modal="true">
      <div class="modal-header">
        <h2 class="modal-title">Replace Photo — {{ reuploadTarget.name }}</h2>
        <button class="btn btn-icon btn-ghost" @click="closeReupload" aria-label="Close"><X :size="18" /></button>
      </div>
      <div class="modal-body">
        <p style="font-size: var(--text-sm); color: var(--text-secondary); margin: 0 0 1rem;">
          Upload a clear, well-lit frontal photo. The face must be centred and unobstructed.
        </p>
        <div
          class="photo-drop"
          :class="{ 'has-photo': reuploadPreview }"
          @click="reuploadInput.click()"
        >
          <template v-if="reuploadPreview">
            <img :src="reuploadPreview" alt="Preview" class="photo-preview" />
            <div class="photo-overlay"><Camera :size="20" /><span>Change photo</span></div>
          </template>
          <template v-else>
            <Upload :size="24" class="drop-icon" />
            <p class="drop-text">Click to select a photo</p>
          </template>
        </div>
        <input ref="reuploadInput" type="file" accept="image/jpeg,image/png" style="display:none;" @change="onReuploadFileChange" />
        <div v-if="reuploadError" class="alert alert-error" style="margin-top: 0.75rem;">{{ reuploadError }}</div>
      </div>
      <div class="modal-footer">
        <button class="btn btn-secondary" @click="closeReupload">Cancel</button>
        <button class="btn btn-primary" :disabled="reuploadBusy || !reuploadFile" @click="submitReupload">
          <span v-if="reuploadBusy" class="spinner" aria-hidden="true"></span>
          {{ reuploadBusy ? 'Updating…' : 'Save New Photo' }}
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import api from '../../services/api.js'
import { Users, UserPlus, X, Upload, Camera } from 'lucide-vue-next'

const students       = ref([])
const loading        = ref(true)
const error          = ref(false)

const courses        = ref([])
const coursesLoading = ref(false)

const showModal  = ref(false)
const submitting = ref(false)
const formError  = ref('')
const dragOver   = ref(false)
const photoInput = ref(null)
const photoPreview = ref(null)
const photoFile    = ref(null)

const form = ref({
  name: '', email: '', courseId: '',
})

const canSubmit = computed(() =>
  form.value.name.trim() &&
  form.value.courseId &&
  photoFile.value
)

async function fetchStudents() {
  loading.value = true
  error.value   = false
  try {
    const { data } = await api.get('/admin/students')
    students.value = data
  } catch {
    error.value = true
  } finally {
    loading.value = false
  }
}

async function fetchCourses() {
  coursesLoading.value = true
  try {
    const { data } = await api.get('/admin/courses')
    courses.value = data
  } catch { /* ignore — dropdown will show empty */ }
  finally { coursesLoading.value = false }
}

function openModal() {
  showModal.value = true
  if (courses.value.length === 0) fetchCourses()
}

function closeModal() {
  showModal.value  = false
  formError.value  = ''
  photoPreview.value = null
  photoFile.value    = null
  form.value = { name: '', email: '', courseId: '' }
}

function onFileChange(e) {
  const file = e.target.files?.[0]
  if (file) setPhoto(file)
}

function onDrop(e) {
  dragOver.value = false
  const file = e.dataTransfer.files?.[0]
  if (file && file.type.startsWith('image/')) setPhoto(file)
}

function setPhoto(file) {
  photoFile.value = file
  const reader = new FileReader()
  reader.onload = (e) => { photoPreview.value = e.target.result }
  reader.readAsDataURL(file)
}

async function submitStudent() {
  submitting.value = true
  formError.value  = ''
  try {
    const fd = new FormData()
    fd.append('name',     form.value.name.trim())
    fd.append('email',    form.value.email.trim())
    fd.append('courseId', form.value.courseId)
    fd.append('photo',    photoFile.value)

    const { data } = await api.post('/admin/students', fd, {
      headers: { 'Content-Type': 'multipart/form-data' },
    })
    students.value.push(data)
    closeModal()
  } catch (err) {
    formError.value = err.response?.status === 409
      ? 'A student with that ID already exists.'
      : err.response?.data?.message || 'Failed to register student. Please try again.'
  } finally {
    submitting.value = false
  }
}

const reuploadTarget  = ref(null)   // the student whose photo is being replaced
const reuploadFile    = ref(null)
const reuploadPreview = ref(null)
const reuploadError   = ref('')
const reuploadBusy    = ref(false)
const reuploadInput   = ref(null)

function openReupload(student) {
  reuploadTarget.value  = student
  reuploadFile.value    = null
  reuploadPreview.value = null
  reuploadError.value   = ''
}

function closeReupload() {
  reuploadTarget.value = null
}

function onReuploadFileChange(e) {
  const file = e.target.files?.[0]
  if (file) {
    reuploadFile.value = file
    const reader = new FileReader()
    reader.onload = (ev) => { reuploadPreview.value = ev.target.result }
    reader.readAsDataURL(file)
  }
}

async function submitReupload() {
  if (!reuploadFile.value || !reuploadTarget.value) return
  reuploadBusy.value  = true
  reuploadError.value = ''
  try {
    const fd = new FormData()
    fd.append('photo', reuploadFile.value)
    const { data } = await api.post(`/admin/students/${reuploadTarget.value.id}/photo`, fd, {
      headers: { 'Content-Type': 'multipart/form-data' },
    })
    // Update the row in-place
    const idx = students.value.findIndex(s => s.id === data.id)
    if (idx !== -1) students.value[idx] = data
    closeReupload()
  } catch {
    reuploadError.value = 'Failed to update photo. Please try again.'
  } finally {
    reuploadBusy.value = false
  }
}

onMounted(fetchStudents)
</script>

<style scoped>
.mono-cell { font-family: 'Courier New', monospace; font-size: 0.8125rem; color: var(--text-secondary); }

.field-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0.75rem;
}

.optional-label {
  font-size: var(--text-xs);
  color: var(--text-muted);
  font-weight: 400;
}

/* ── Photo drop zone ─────────────────────────── */
.photo-drop {
  position: relative;
  border: 2px dashed var(--border);
  border-radius: var(--radius);
  padding: 1.75rem 1rem;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 0.375rem;
  cursor: pointer;
  transition: border-color 0.15s, background 0.15s;
  background: var(--bg);
  min-height: 130px;
  overflow: hidden;
}
.photo-drop:hover,
.photo-drop-active { border-color: var(--primary); background: var(--primary-surface); }

.drop-icon { color: var(--text-muted); }
.drop-text { font-size: var(--text-sm); font-weight: 500; color: var(--text-secondary); margin: 0; }
.drop-hint { font-size: var(--text-xs); color: var(--text-muted); margin: 0; }

.has-photo { padding: 0; border-style: solid; border-color: var(--primary); }

.photo-preview {
  width: 100%;
  height: 140px;
  object-fit: cover;
  display: block;
}

.photo-overlay {
  position: absolute;
  inset: 0;
  background: rgba(0,0,0,0.45);
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 0.375rem;
  color: #fff;
  font-size: var(--text-xs);
  font-weight: 500;
  opacity: 0;
  transition: opacity 0.15s;
}
.photo-drop:hover .photo-overlay { opacity: 1; }
</style>
