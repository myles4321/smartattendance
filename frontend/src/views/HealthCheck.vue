<template>
  <div style="font-family: monospace; padding: 2rem;">
    <h2>SmartAttendance - Phase 0 Health Check</h2>

    <div v-if="loading">Calling backend...</div>

    <div v-else-if="error" style="color: red;">
      Backend unreachable: {{ error }}
    </div>

    <div v-else>
      <p>Backend response: <strong>{{ JSON.stringify(status) }}</strong></p>
      <p style="color: green;">Frontend and backend are connected.</p>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '../services/api.js'

const status = ref(null)
const loading = ref(true)
const error = ref(null)

onMounted(async () => {
  try {
    const response = await api.get('/health')
    status.value = response.data
  } catch (err) {
    error.value = err.message
  } finally {
    loading.value = false
  }
})
</script>
