<template>
  <AppShell v-if="showShell">
    <router-view />
  </AppShell>
  <router-view v-else />
</template>

<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { useAuthStore } from './stores/auth.js'
import AppShell from './components/layout/AppShell.vue'

const route     = useRoute()
const authStore = useAuthStore()

const publicRouteNames = new Set(['login', 'accept-invite', 'checkin', 'not-found', 'health'])

const showShell = computed(() =>
  authStore.isAuthenticated && !publicRouteNames.has(route.name)
)
</script>
