<script setup lang="ts">
import { RouterLink } from 'vue-router'
import BookCover from './BookCover.vue'
import { conditionLabels, statusLabels } from '../data/demo'
import type { Listing } from '../types/listing'
withDefaults(defineProps<{ book: Listing; missingFields?: string[] }>(), {
  missingFields: () => [],
})
</script>

<template>
  <article class="book-card">
    <RouterLink
      :to="`/listings/${book.id}`"
      class="book-card-link"
      :aria-label="`查看${book.title}详情`"
    >
      <div class="book-card-image">
        <BookCover :book="book" />
        <span
          class="badge card-status"
          :class="book.status === 'ON_SALE' ? 'badge-green' : 'badge-amber'"
          >{{ statusLabels[book.status] }}</span
        >
      </div>
      <div class="book-card-content">
        <p class="book-publisher">{{ book.publisher }}</p>
        <h3>{{ book.title }}</h3>
        <div class="book-meta">
          <span>{{ book.edition || '版本未填写' }}</span
          ><span class="meta-dot">·</span><span>{{ conditionLabels[book.condition] }}</span>
        </div>
        <p v-if="missingFields.length" class="missing-label">
          未填写：{{ missingFields.join('、') }}
        </p>
        <div class="book-card-bottom">
          <span class="book-price"><small>¥</small>{{ Number(book.price).toFixed(2) }}</span
          ><span class="seller"
            ><i>{{ book.seller.slice(0, 1) }}</i
            >{{ book.seller }}</span
          >
        </div>
      </div>
    </RouterLink>
  </article>
</template>
