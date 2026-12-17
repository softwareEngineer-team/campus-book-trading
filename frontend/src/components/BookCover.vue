<script setup lang="ts">
import { ref, watch } from 'vue'
import type { Listing } from '../types/listing'
const props = defineProps<{ book: Listing }>()
const imageFailed = ref(false)
watch(
  () => props.book.coverImageId,
  () => {
    imageFailed.value = false
  },
)
</script>

<template>
  <img
    v-if="book.coverImageId && !imageFailed"
    @error="imageFailed = true"
    class="listing-photo"
    :src="`/api/v1/images/${book.coverImageId}`"
    :alt="`${book.title}实物封面`"
  />
  <div
    v-else
    class="book-cover"
    :style="{ '--cover-bg': book.color, '--cover-ink': book.accent }"
    aria-hidden="true"
  >
    <div class="cover-topline">
      <span>{{
        imageFailed ? '封面暂不可用' : book.color ? '拾页 · 教材示意' : '暂无实物封面'
      }}</span
      ><span>BOOK / {{ String(book.id).padStart(2, '0') }}</span>
    </div>
    <div class="cover-title">{{ book.title }}</div>
    <div class="cover-subtitle">{{ book.subtitle }}</div>
    <div class="cover-art"><i></i><i></i><i></i></div>
    <div class="cover-bottom">
      <span>{{ book.edition || '版本未填写' }}</span
      ><span>{{ book.coverLabel }}</span>
    </div>
  </div>
</template>

<style scoped>
.listing-photo {
  width: 100%;
  height: 100%;
  min-height: 220px;
  object-fit: contain;
  background: #f4f5f2;
}
</style>
