<script setup lang="ts">
import ReportForm from '../components/ReportForm.vue'
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  getReservation,
  getReservations,
  respond,
  statusLabels,
  type Reservation,
} from '../api/reservations'
import { useAuthStore } from '../stores/auth'
import { ApiError } from '../api/http'
import StatusBadge from '../components/StatusBadge.vue'
import EmptyState from '../components/EmptyState.vue'
import AppIcon from '../components/AppIcon.vue'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const detail = computed(() => route.name === 'reservation-detail')
const role = computed(() => (route.query.role === 'SELLER' ? 'SELLER' : 'BUYER'))
const filter = computed(() => String(route.query.status ?? ''))
const page = computed(() => Number(route.query.page ?? 1))
const size = 12
const items = ref<Reservation[]>([])
const total = ref(0)
const pages = computed(() => Math.max(1, Math.ceil(total.value / size)))
const loading = ref(false)
const busy = ref(false)
const error = ref('')
const feedback = ref('')
let request = 0

function navigate(nextRole: string, status = '', nextPage = 1) {
  router.push({
    name: 'my-reservations',
    query: { role: nextRole, status: status || undefined, page: nextPage },
  })
}

async function load() {
  const current = ++request
  loading.value = true
  error.value = ''
  items.value = []
  try {
    const data = detail.value
      ? { items: [await getReservation(String(route.params.id))], total: 1 }
      : await getReservations(role.value, filter.value, page.value, size)
    if (current !== request) return
    items.value = data.items
    total.value = data.total
    if (!detail.value && page.value > pages.value) navigate(role.value, filter.value, pages.value)
  } catch (e) {
    if (current === request) {
      error.value = e instanceof Error ? e.message : '加载预约失败'
      if (e instanceof ApiError && e.status === 401) await auth.restore()
    }
  } finally {
    if (current === request) loading.value = false
  }
}

watch(
  [() => route.fullPath, () => auth.user?.id],
  () => {
    feedback.value = ''
    if (auth.user) load()
    else {
      ++request
      items.value = []
      router.replace({ name: 'login', query: { redirect: route.fullPath } })
    }
  },
  { immediate: true },
)

function buying(row: Reservation) {
  return row.buyerId === auth.user?.id
}

async function handle(row: Reservation) {
  const label = buying(row) ? '取消' : '拒绝'
  if (busy.value || !window.confirm(`确定要${label}《${row.title}》的预约吗？`)) return
  const current = request
  busy.value = true
  feedback.value = ''
  try {
    await respond(row.id, buying(row) ? 'cancel' : 'reject')
    if (current === request) {
      feedback.value = '预约已' + label
      await load()
    }
  } catch (e) {
    if (current !== request) return
    feedback.value = e instanceof Error ? e.message : '处理失败'
    if (e instanceof ApiError && e.status === 409) await load()
    if (e instanceof ApiError && e.status === 401) await auth.restore()
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <div class="container interior-page">
    <div class="page-heading">
      <p class="eyebrow">MY RESERVATIONS</p>
      <h1>{{ detail ? '预约详情' : '我的预约' }}</h1>
      <p>申请后教材仍在售。接受预约和私聊暂未开放。</p>
    </div>
    <div v-if="!detail" class="controls workspace-tabs">
      <div class="tabs" aria-label="预约身份">
        <button
          v-for="key in ['BUYER', 'SELLER']"
          :key="key"
          :class="{ active: role === key }"
          :aria-pressed="role === key"
          @click="navigate(key)"
        >
          {{ key === 'BUYER' ? '我买入的' : '我卖出的' }}
        </button>
      </div>
      <label class="reservation-status-filter">
        <span>预约状态</span>
        <span class="status-select-wrapper">
          <select
            class="select-control"
            aria-label="预约状态"
            :value="filter"
            @change="navigate(role, ($event.target as HTMLSelectElement).value)"
          >
            <option value="">全部状态</option>
            <option v-for="(label, key) in statusLabels" :key="key" :value="key">
              {{ label }}
            </option>
          </select>
          <AppIcon name="chevron" :size="16" />
        </span>
      </label>
    </div>
    <p v-if="feedback" role="status" class="notice">{{ feedback }}</p>
    <p v-if="loading" role="status">正在加载预约…</p>
    <div v-else-if="error" class="notice notice-error" role="alert">
      {{ error }} <button @click="load">重试</button>
    </div>
    <EmptyState
      v-else-if="!items.length"
      title="暂无符合条件的预约"
      description="可以切换身份或查看其他预约状态。"
      icon="clock"
    />
    <div v-else class="record-list">
      <article
        v-for="row in items"
        :key="row.id"
        class="surface record-card"
        :class="{ 'reservation-detail-card': detail }"
      >
        <div class="record-content">
          <p class="record-caption">
            {{ buying(row) ? '卖家 ' + row.seller : '买家 ' + row.buyer }}
          </p>
          <h2>
            {{ row.title }} <span class="record-price">¥{{ Number(row.price).toFixed(2) }}</span>
          </h2>
          <p>申请时间 {{ new Date(row.createdAt).toLocaleString('zh-CN') }}</p>
          <p v-if="row.cancelReason">{{ row.cancelReason }}</p>
          <RouterLink v-if="detail" class="text-link" :to="'/listings/' + row.listingId"
            >查看教材</RouterLink
          >
        </div>
        <StatusBadge :tone="row.status === 'PENDING' ? 'amber' : 'neutral'">{{
          statusLabels[row.status]
        }}</StatusBadge>
        <div class="actions">
          <RouterLink
            v-if="!detail"
            class="button button-secondary"
            :to="{ name: 'reservation-detail', params: { id: row.id }, query: route.query }"
            >查看详情</RouterLink
          >
          <button
            v-if="row.status === 'PENDING'"
            class="button button-secondary"
            :disabled="busy"
            @click="handle(row)"
          >
            {{ buying(row) ? '取消预约' : '拒绝预约' }}
          </button>
          <ReportForm
            v-if="detail"
            label="举报交易对方"
            :target="{
              targetType: 'USER',
              reservationId: row.id,
              targetUserId: buying(row) ? row.sellerId : row.buyerId,
            }"
          />
        </div>
      </article>
      <div v-if="!detail && pages > 1" class="controls">
        <button
          class="button button-secondary"
          :disabled="page <= 1"
          @click="navigate(role, filter, page - 1)"
        >
          上一页
        </button>
        <span>第 {{ page }} / {{ pages }} 页 · 共 {{ total }} 条</span>
        <button
          class="button button-secondary"
          :disabled="page >= pages"
          @click="navigate(role, filter, page + 1)"
        >
          下一页
        </button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.controls,
.actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
}
.controls {
  justify-content: space-between;
}
.reservation-status-filter {
  display: inline-flex;
  align-items: center;
  gap: 12px;
  color: var(--color-muted);
  font-size: 14px;
}
.status-select-wrapper {
  position: relative;
}
.status-select-wrapper .select-control {
  width: auto;
  min-width: 150px;
  min-height: 46px;
  appearance: none;
  padding-right: 42px;
}
.status-select-wrapper > svg {
  position: absolute;
  right: 14px;
  top: 50%;
  transform: translateY(-50%);
  pointer-events: none;
  color: var(--color-primary);
}
.record-content {
  overflow-wrap: anywhere;
}
.record-content a {
  display: inline-block;
  margin-top: 12px;
  text-decoration: underline;
}
@media (max-width: 640px) {
  .actions {
    width: 100%;
  }
}
</style>
