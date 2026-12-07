<script setup lang="ts">
import type { DemoBook } from '../data/demo'
defineProps<{ book: DemoBook }>()
</script>

<template>
  <div
    class="book-cover"
    :style="{ '--cover-bg': book.color, '--cover-ink': book.accent }"
    aria-hidden="true"
  >
    <div class="cover-topline">
      <span>拾页 · 教材示意</span><span>BOOK / {{ String(book.id).padStart(2, '0') }}</span>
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
