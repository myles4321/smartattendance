<template>
  <div class="min-h-screen bg-gray-50 flex items-center justify-center p-4">
    <div class="bg-white rounded-2xl shadow-sm border border-gray-100 p-10 max-w-md w-full text-center">
      <div class="text-6xl font-bold text-gray-200 mb-2">404</div>
      <h1 class="text-xl font-semibold text-gray-800 mb-2">Page not found</h1>
      <p class="text-gray-500 text-sm mb-8">
        The page you're looking for doesn't exist or you don't have permission to view it.
      </p>
      <router-link
        to="/login"
        class="inline-block bg-indigo-600 hover:bg-indigo-700 text-white text-sm font-medium px-6 py-2.5 rounded-lg transition-colors"
      >
        Back to login
      </router-link>
    </div>
  </div>
</template>
