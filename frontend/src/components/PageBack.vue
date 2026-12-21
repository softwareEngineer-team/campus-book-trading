<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppIcon from './AppIcon.vue'
import { returnToPreviousPage } from '../router/back'
const route = useRoute()
const router = useRouter()
const fallback = computed(() => {
  if (route.name === 'edit-listing')
    return { name: 'listing-detail', params: { id: route.params.id }, query: route.query }
  if (route.name === 'reservation-detail') return { name: 'my-reservations', query: route.query }
  if (route.name === 'listing-detail' && route.query.from === 'my-listings') {
    return { name: 'my-listings', query: { status: route.query.status, page: route.query.page } }
  }
  return { path: '/' }
})
</script>
<template>
  <nav v-if="route.name !== 'explore'" class="container page-navigation" aria-label="页面返回">
    <button type="button" class="back-link" @click="returnToPreviousPage(router, fallback)">
      <AppIcon name="back" :size="18" />返回上一页
    </button>
    <RouterLink
      v-if="route.name === 'reservation-detail'"
      :to="{ name: 'my-reservations', query: route.query }"
      class="text-link"
      >我的预约</RouterLink
    >
  </nav>
</template>
