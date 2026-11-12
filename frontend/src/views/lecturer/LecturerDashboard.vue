<template>
  <div class="page-content">
    <div class="page-hdr">
      <div>
        <h1 class="page-title">My Courses</h1>
        <p class="page-subtitle">Select a course to manage sessions and attendance</p>
      </div>
    </div>

    <div v-if="loading" class="courses-grid">
      <div v-for="n in 2" :key="n" class="skeleton" style="height: 130px; border-radius: var(--radius-lg);" />
    </div>

    <div v-else-if="error" class="alert alert-error">
      Could not load your courses.
      <button class="btn btn-sm btn-danger-soft" style="margin-left: auto;" @click="fetchCourses">Retry</button>
    </div>

    <div v-else-if="courses.length === 0" class="card card-padded" style="text-align: center; padding: 3rem;">
      <BookOpen :size="36" style="color: var(--text-muted); margin-bottom: 0.75rem;" />
      <p style="font-weight: 600; margin: 0 0 0.375rem; color: var(--text);">No courses assigned</p>
      <p style="font-size: var(--text-sm); color: var(--text-secondary); margin: 0;">
        Contact your administrator to get courses assigned to your account.
      </p>
    </div>

    <div v-else class="courses-grid">
      <router-link
        v-for="course in courses"
        :key="course.id"
        :to="{ name: 'course-detail', params: { courseId: course.id }, query: { name: course.name, code: course.courseCode } }"
        class="course-card"
      >
        <div class="course-accent" />
        <div class="course-body">
          <span class="badge badge-primary" style="margin-bottom: 0.75rem;">{{ course.courseCode }}</span>
          <h3 class="course-name">{{ course.name }}</h3>
          <span class="course-cta">
            View course
            <ArrowRight :size="14" />
          </span>
        </div>
      </router-link>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '../../services/api.js'
import { BookOpen, ArrowRight } from 'lucide-vue-next'

const courses = ref([])
const loading = ref(true)
const error   = ref(false)

async function fetchCourses() {
  loading.value = true
  error.value   = false
  try {
    const { data } = await api.get('/lecturer/courses')
    courses.value = data
  } catch {
    error.value = true
  } finally {
    loading.value = false
  }
}

onMounted(fetchCourses)
</script>

<style scoped>
.courses-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: 1rem;
}

.course-card {
  display: flex;
  text-decoration: none;
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: var(--radius-lg);
  overflow: hidden;
  transition: box-shadow 0.2s, border-color 0.2s, transform 0.2s;
}

.course-card:hover {
  border-color: var(--primary-border);
  box-shadow: var(--shadow-md);
  transform: translateY(-1px);
}

.course-accent {
  width: 4px;
  background: var(--primary);
  flex-shrink: 0;
}

.course-body {
  padding: 1.25rem 1.25rem 1.25rem 1.125rem;
  display: flex;
  flex-direction: column;
  flex: 1;
}

.course-name {
  font-size: var(--text-base);
  font-weight: 600;
  color: var(--text);
  margin: 0 0 auto;
  padding-bottom: 0.875rem;
  line-height: 1.4;
}

.course-cta {
  display: inline-flex;
  align-items: center;
  gap: 0.3125rem;
  font-size: var(--text-xs);
  font-weight: 500;
  color: var(--text-muted);
  transition: color 0.15s;
}

.course-card:hover .course-cta { color: var(--primary); }
</style>
