<script setup lang="ts">
import ReportForm from '../components/ReportForm.vue'
import { ref, watch, onUnmounted } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import BookCover from '../components/BookCover.vue'
import { conditionLabels, statusLabels } from '../data/demo'
import { getListing, imageUrl, type Listing } from '../api/listings'
import { useAuthStore } from '../stores/auth'
import { applyReservation } from '../api/reservations'
import { ApiError } from '../api/http'

const auth = useAuthStore()
const route = useRoute()
const book = ref<Listing | null>(null)
const loading = ref(false)
const error = ref('')

let request = 0

async function load() {
  const current = ++request

  book.value = null
  loading.value = true
  error.value = ''

  try {
    const result = await getListing(String(route.params.id))

    if (current === request) {
      book.value = result
    }
  } catch (e) {
    if (current === request) {
      error.value = e instanceof Error ? e.message : '无法查看教材'
    }
  } finally {
    if (current === request) {
      loading.value = false
    }
  }
}

const applying = ref(false)
const feedback = ref('')

async function apply() {
  const target = book.value
  if (!target || applying.value) return
  applying.value = true
  feedback.value = ''
  try {
    const reservation = await applyReservation(target.id)
    if (book.value === target) target.activeReservationId = reservation.id
  } catch (e) {
    if (book.value !== target) return
    feedback.value = e instanceof Error ? e.message : '申请失败'
    if (e instanceof ApiError && e.status === 409) await load()
    if (e instanceof ApiError && e.status === 401) await auth.restore()
  } finally {
    applying.value = false
  }
}

watch(
  [() => route.params.id, () => auth.user?.id],
  () => {
    feedback.value = ''
    load()
  },
  { immediate: true },
)

onUnmounted(() => {
  ++request
})
</script>

<template>
  <div class="container interior-page">
    <p v-if="loading" role="status">正在加载教材…</p>

    <div v-if="error" class="notice notice-error" role="alert">
      <span>{{ error }}</span>
      <button type="button" @click="load">重试</button>
    </div>

    <div v-if="book" class="detail-layout">
      <div class="detail-cover">
        <BookCover :book="book" />

        <img
          v-for="image in book.images?.filter((item) => !item.isCover)"
          :key="image.id"
          :src="imageUrl(image.id)"
          alt="教材实物照片"
          style="max-width: 100%"
        />
      </div>

      <section class="detail-info">
        <p class="eyebrow">BOOK DETAILS / 教材详情</p>

        <div class="detail-title-row">
          <h1>{{ book.title }}</h1>

          <span
            class="badge"
            :class="{
              'badge-green': book.status === 'ON_SALE',
              'badge-amber': book.status === 'RESERVED',
              'badge-neutral': book.status === 'SOLD' || book.status === 'WITHDRAWN',
            }"
          >
            {{ statusLabels[book.status] }}
          </span>
        </div>

        <p class="detail-author">{{ book.author || '作者未填写' }} · {{ book.publisher }}</p>

        <p class="detail-price">
          <small>¥</small>{{ Number(book.price).toFixed(2) }}
          <span>线下交付及付款</span>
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
            <dt>适用专业</dt>
            <dd>{{ book.major || '未填写' }}</dd>
          </div>

          <div>
            <dt>ISBN</dt>
            <dd>{{ book.isbn || '未填写' }}</dd>
          </div>

          <div>
            <dt>发布同学</dt>
            <dd>{{ book.seller }}</dd>
          </div>
        </dl>

        <h2>关于这本教材</h2>

        <p class="detail-description">
          {{ book.description || '卖家暂未填写使用情况说明。' }}
        </p>

        <RouterLink
          v-if="book.canEdit"
          class="button button-secondary"
          :to="{ name: 'edit-listing', params: { id: book.id }, query: route.query }"
          >编辑教材</RouterLink
        >
        <RouterLink
          v-if="book.sellerId === auth.user?.id"
          to="/me/listings"
          class="button button-secondary"
          >我的教材</RouterLink
        >
        <p v-if="feedback" class="notice notice-error" role="alert">{{ feedback }}</p>
        <RouterLink
          v-if="book.activeReservationId"
          class="button button-secondary"
          :to="'/reservations/' + book.activeReservationId"
        >
          已申请 · 查看预约
        </RouterLink>
        <button v-else-if="book.status !== 'ON_SALE'" class="button button-primary" disabled>
          {{ statusLabels[book.status] }}
        </button>
        <RouterLink
          v-else-if="!auth.user"
          :to="{ name: 'login', query: { redirect: route.fullPath } }"
          class="button button-primary"
        >
          登录后申请预约
        </RouterLink>

        <button v-else-if="book.sellerId === auth.user.id" class="button button-primary" disabled>
          不能预约自己的教材
        </button>
        <button
          v-else
          class="button button-primary"
          type="button"
          :disabled="applying"
          @click="apply"
        >
          {{ applying ? '正在申请…' : '申请预约' }}
        </button>
        <ReportForm
          v-if="
            auth.user &&
            auth.user.id !== book.sellerId &&
            ['ON_SALE', 'RESERVED'].includes(book.status)
          "
          :key="book.id"
          label="举报教材"
          :target="{ targetType: 'LISTING', targetListingId: book.id }"
        />
      </section>
    </div>

    <section v-if="!loading && !error && !book" class="empty-state">
      <AppIcon name="book" :size="32" />
      <h1>没有找到这本教材</h1>
      <p>教材链接可能有误，请返回广场查看。</p>
      <RouterLink class="button button-primary" to="/"> 返回教材广场 </RouterLink>
    </section>
  </div>
</template>
