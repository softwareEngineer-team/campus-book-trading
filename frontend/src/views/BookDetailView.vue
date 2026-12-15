<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { listingDetail, type ListingDetail } from '../api/listings'
import AppIcon from '../components/AppIcon.vue'
import BookCover from '../components/BookCover.vue'
import StatusBadge from '../components/StatusBadge.vue'
import { conditionLabels, demoBooks, listingStatusTones, statusLabels } from '../data/demo'

import { returnToPreviousPage } from '../router/back'

const route = useRoute()
const router = useRouter()
const fromMine = computed(() => route.query.from === 'my-listings')
const backTo = computed(() =>
  fromMine.value
    ? { name: 'my-listings', query: { status: route.query.status, page: route.query.page } }
    : { name: 'explore' },
)
const demo = computed(() =>
  route.query.demo === '1'
    ? demoBooks.find((item) => item.id === Number(route.params.id))
    : undefined,
)
const detail = ref<ListingDetail>()
const loading = ref(false)
const error = ref('')
const book = computed(() => demo.value ?? detail.value?.listing)
const cover = computed(() => detail.value?.photos.find((photo) => photo.cover))

watch(
  () => [route.params.id, route.query.demo] as const,
  async ([id, sample], _, onCleanup) => {
    detail.value = undefined
    error.value = ''
    loading.value = false
    if (sample === '1' || typeof id !== 'string' || !/^\d+$/.test(id)) return
    let current = true
    onCleanup(() => {
      current = false
    })
    loading.value = true
    try {
      const result = await listingDetail(id)
      if (current) detail.value = result
    } catch (cause) {
      if (current) error.value = cause instanceof Error ? cause.message : '无法加载教材详情'
    } finally {
      if (current) loading.value = false
    }
  },
  { immediate: true },
)
</script>
<template>
  <div class="container interior-page">
    <button
      type="button"
      class="button button-secondary button-small detail-back"
      @click="returnToPreviousPage(router, backTo)"
    >
      <AppIcon name="back" :size="16" />返回上一页
    </button>
    <p v-if="loading" role="status">正在加载教材…</p>
    <div v-else-if="book" class="detail-layout">
      <div class="detail-cover">
        <BookCover v-if="demo" :book="demo" />
        <img
          v-else-if="cover"
          class="detail-photo"
          :src="cover.url"
          :alt="`${book.title}的实物封面`"
        />
        <div v-if="detail" class="photo-grid">
          <a
            v-for="(photo, index) in detail.photos.filter((item) => !item.cover)"
            :key="photo.id"
            :href="photo.url"
            class="photo-item"
            target="_blank"
            rel="noopener"
          >
            <img :src="photo.url" :alt="`查看实物照片 ${index + 2}`" />
          </a>
        </div>
        <p v-if="demo">封面为样式示意。</p>
      </div>
      <section class="detail-info">
        <p v-if="demo" class="eyebrow">教材详情参考</p>
        <div class="detail-title-row">
          <h1>{{ book.title }}</h1>
          <StatusBadge :tone="listingStatusTones[book.status]">{{
            statusLabels[book.status]
          }}</StatusBadge>
        </div>
        <p class="detail-author">
          {{ book.author ? book.author + ' · ' : '' }}{{ book.publisher }}
        </p>
        <p class="detail-price">
          <small>¥</small>{{ Number(book.price).toFixed(2) }}<span>线下交付及付款</span>
        </p>
        <dl class="detail-facts">
          <div>
            <dt>教材版本</dt>
            <dd>{{ book.edition || '未填写' }}</dd>
          </div>
          <div>
            <dt>教材成色</dt>
            <dd>{{ conditionLabels[book.condition] }}</dd>
          </div>
          <div>
            <dt>适用课程</dt>
            <dd>{{ book.course || '未填写' }}</dd>
          </div>
          <div>
            <dt>发布同学</dt>
            <dd>{{ book.seller }}</dd>
          </div>
        </dl>
        <h2 v-if="book.description">关于这本教材</h2>
        <p v-if="book.description" class="detail-description">{{ book.description }}</p>
        <div v-if="demo" class="notice">
          <AppIcon name="info" :size="18" /><span
            >当前为示例详情，不会创建真实预约。预约确认后，双方可沟通线下交接。</span
          >
        </div>
        <RouterLink
          v-if="detail?.canEdit"
          :to="{
            name: 'edit-listing',
            params: { id: book.id },
            query: fromMine ? route.query : {},
          }"
          class="button button-secondary"
          >编辑教材</RouterLink
        >
        <button
          v-else-if="book.status === 'ON_SALE' || book.status === 'RESERVED'"
          class="button button-primary"
          disabled
        >
          {{ book.status === 'RESERVED' ? '已被预约' : '预约购买 · 待接入' }}
        </button>
      </section>
    </div>
    <section v-else class="empty-state">
      <AppIcon name="book" :size="32" />
      <h1>没有找到这本教材</h1>
      <p role="alert">{{ error || '教材链接可能有误。' }}</p>
    </section>
  </div>
</template>

<style scoped>
.detail-back {
  margin-bottom: 1.25rem;
}
.detail-photo {
  display: block;
  width: 100%;
  max-height: 32rem;
  object-fit: contain;
}
</style>
