<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { ApiError } from '../api/http'
import { closeListing, imageUrl, myListings, type Listing } from '../api/listings'
import AppIcon from '../components/AppIcon.vue'
import EmptyState from '../components/EmptyState.vue'
import StatusBadge from '../components/StatusBadge.vue'
import { conditionLabels, listingStatusTones, statusLabels, type ListingStatus } from '../data/demo'

const route = useRoute()
const router = useRouter()
const filters = ['', 'ON_SALE', 'RESERVED', 'SOLD', 'WITHDRAWN'] as const
const filter = computed(() => filters.find((status) => status === route.query.status) ?? '')
const page = computed(() => {
  const value = Number(route.query.page)
  return Number.isSafeInteger(value) && value > 0 ? value : 1
})
const returnQuery = computed(() => ({
  from: 'my-listings',
  status: filter.value || undefined,
  page: page.value > 1 ? String(page.value) : undefined,
}))
const pageSize = 20
const total = ref(0)
const records = ref<Listing[]>([])
const loading = ref(false)
const error = ref('')
const actionNotice = ref<{ message: string; failed: boolean }>()
let noticeTimer: number | undefined

function dismissNotice() {
  window.clearTimeout(noticeTimer)
  actionNotice.value = undefined
}

function showActionNotice(message: string, failed = false) {
  dismissNotice()
  actionNotice.value = { message, failed }
  noticeTimer = window.setTimeout(dismissNotice, failed ? 5000 : 3000)
}
const busy = ref(false)
type ListingAction = 'withdraw' | 'mark-sold'
const confirmation = ref<HTMLDialogElement>()
const pendingAction = ref<{ book: Listing; action: ListingAction }>()
const isWithdrawal = computed(() => pendingAction.value?.action === 'withdraw')

function askToClose(book: Listing, action: ListingAction) {
  if (busy.value) return
  pendingAction.value = { book, action }
  confirmation.value?.showModal()
}

function confirmAction() {
  const pending = pendingAction.value
  if (!pending || busy.value) return
  confirmation.value?.close()
  void close(pending.book, pending.action)
}
let loadVersion = 0
const actionKeys = new Map<string, string>()
let active = true

onBeforeUnmount(() => {
  active = false
  loadVersion++
  dismissNotice()
})

function report(cause: unknown) {
  if (cause instanceof ApiError && cause.status === 401) {
    void router.push({ name: 'login', query: { redirect: route.fullPath } })
  }
  return cause instanceof ApiError ? cause.message : '操作失败，请重试。'
}

async function refresh() {
  const version = ++loadVersion
  loading.value = true
  error.value = ''
  try {
    const data = await myListings(filter.value, page.value)
    if (version !== loadVersion) return
    total.value = data.total
    const lastPage = Math.max(1, Math.ceil(data.total / pageSize))
    if (page.value > lastPage) {
      await goToPage(lastPage)
      return
    }
    records.value = data.items
  } catch (cause) {
    if (version === loadVersion) error.value = report(cause)
  } finally {
    if (version === loadVersion) loading.value = false
  }
}

function goToPage(value: number, status: ListingStatus | '' = filter.value) {
  return router.replace({
    query: { status: status || undefined, page: value > 1 ? String(value) : undefined },
  })
}

function selectFilter(status: ListingStatus | '') {
  dismissNotice()
  void goToPage(1, status)
}

async function close(book: Listing, action: ListingAction) {
  busy.value = true
  dismissNotice()
  const scope = `${book.id}/${action}`
  const key = actionKeys.get(scope) ?? crypto.randomUUID()
  actionKeys.set(scope, key)
  try {
    await closeListing(book.id, action, key)
    if (!active) return
    actionKeys.delete(scope)
    showActionNotice(`《${book.title}》已${action === 'withdraw' ? '下架' : '售出'}。`)
    await refresh()
  } catch (cause) {
    if (!active) return
    showActionNotice(report(cause), true)
    if (cause instanceof ApiError && cause.status === 409) await refresh()
  } finally {
    busy.value = false
  }
}

watch([filter, page], refresh, { immediate: true })
</script>

<template>
  <div class="container interior-page">
    <div class="page-heading heading-with-action">
      <h1>我的教材</h1>
      <RouterLink to="/publish" class="button button-primary">
        <AppIcon name="plus" :size="17" />发布教材
      </RouterLink>
    </div>
    <div class="tabs workspace-tabs" aria-label="教材状态筛选">
      <button
        v-for="status in filters"
        :key="status"
        type="button"
        :class="{ active: filter === status }"
        :aria-pressed="filter === status"
        @click="selectFilter(status)"
      >
        {{ status ? statusLabels[status] : '全部' }}
      </button>
    </div>
    <div class="action-notice-region" role="status" aria-live="polite">
      <div
        v-if="actionNotice"
        class="action-notice"
        :class="{ 'action-notice-error': actionNotice.failed }"
      >
        <AppIcon :name="actionNotice.failed ? 'info' : 'check'" :size="17" />
        <span>{{ actionNotice.message }}</span>
      </div>
    </div>
    <p v-if="loading" role="status">正在加载教材…</p>
    <div v-else-if="error" class="notice" role="alert">
      <span>{{ error }}</span>
      <button class="button button-secondary" type="button" @click="refresh">重试</button>
    </div>
    <div v-else-if="records.length" class="book-grid">
      <article v-for="book in records" :key="book.id" class="book-card managed-book-card">
        <RouterLink
          :to="{ name: 'listing-detail', params: { id: book.id }, query: returnQuery }"
          class="book-card-link"
        >
          <div class="book-card-image">
            <img
              v-if="book.coverImageId"
              :src="imageUrl(book.coverImageId)"
              :alt="`${book.title}实物封面`"
              class="listing-cover"
            />
            <StatusBadge class="card-status" :tone="listingStatusTones[book.status]">
              {{ statusLabels[book.status] }}
            </StatusBadge>
          </div>
          <div class="book-card-content">
            <p class="book-publisher">{{ book.publisher }}</p>
            <h3>{{ book.title }}</h3>
            <p>{{ conditionLabels[book.condition] }} · ¥{{ Number(book.price).toFixed(2) }}</p>
          </div>
        </RouterLink>
        <div v-if="book.status === 'ON_SALE'" class="listing-actions">
          <RouterLink
            v-if="!book.hasPending"
            :to="{ name: 'edit-listing', params: { id: book.id }, query: returnQuery }"
            class="listing-action listing-action-edit"
            >编辑</RouterLink
          >
          <p v-else class="muted">有待确认预约，暂不能编辑。</p>
          <button
            class="listing-action listing-action-withdraw"
            type="button"
            :disabled="busy"
            @click="askToClose(book, 'withdraw')"
          >
            主动下架
          </button>
          <button
            class="listing-action"
            type="button"
            :disabled="busy"
            @click="askToClose(book, 'mark-sold')"
          >
            标记售出
          </button>
        </div>
      </article>
    </div>
    <EmptyState v-else title="暂无此状态的教材" description="可切换筛选条件或发布新的教材。" />
    <nav
      v-if="total > pageSize && !loading && !error"
      class="listing-actions"
      aria-label="我的教材分页"
    >
      <button
        class="button button-secondary"
        type="button"
        :disabled="page === 1"
        @click="goToPage(page - 1)"
      >
        上一页
      </button>
      <span>第 {{ page }} / {{ Math.ceil(total / pageSize) }} 页</span>
      <button
        class="button button-secondary"
        type="button"
        :disabled="page * pageSize >= total"
        @click="goToPage(page + 1)"
      >
        下一页
      </button>
    </nav>
    <dialog
      ref="confirmation"
      class="listing-confirmation"
      aria-labelledby="listing-confirm-title"
      aria-describedby="listing-confirm-description"
      @close="pendingAction = undefined"
    >
      <h2 id="listing-confirm-title">
        {{ isWithdrawal ? '下架这本教材？' : '这本教材已经卖出了吗？' }}
      </h2>
      <p id="listing-confirm-description">
        {{
          isWithdrawal
            ? `下架后，《${pendingAction?.book.title}》会从教材广场移除，且无法重新上架。`
            : `确认后，《${pendingAction?.book.title}》将移入「已售出」，无法恢复为在售。`
        }}
        <template v-if="pendingAction?.book.hasPending">待确认的预约也会一并取消。</template>
      </p>
      <div class="confirmation-actions">
        <button
          type="button"
          class="button button-small confirmation-cancel"
          autofocus
          @click="confirmation?.close()"
        >
          取消
        </button>
        <button
          type="button"
          class="button button-small confirmation-submit"
          @click="confirmAction"
        >
          {{ isWithdrawal ? '确认下架' : '标记售出' }}
        </button>
      </div>
    </dialog>
  </div>
</template>

<style scoped>
.managed-book-card {
  display: flex;
  flex-direction: column;
}
.managed-book-card .book-card-link {
  flex: 1;
  height: auto;
}
.managed-book-card .book-card-image {
  aspect-ratio: 4 / 3;
}
.managed-book-card .listing-actions {
  border-top: 1px solid var(--color-border);
}
.listing-cover {
  width: 100%;
  height: 100%;
  object-fit: contain;
}
.listing-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 0.5rem;
  padding: 0.75rem;
}
.listing-actions p {
  flex-basis: 100%;
  margin: 0;
}
.listing-action {
  appearance: none;
  border: 0;
  background: transparent;
  border-radius: 7px;
  color: #315848;
  padding: 0.42rem 0.58rem;
  font: inherit;
  font-size: 0.86rem;
  font-weight: 600;
  cursor: pointer;
}
.listing-action:hover:not(:disabled) {
  background: #edf1e9;
}
.listing-action-edit {
  background: #edf1e9;
}
.listing-action-edit:hover {
  background: #dce8dd;
}
.listing-action-withdraw {
  color: #895b48;
}
.listing-action:disabled {
  opacity: 0.55;
  cursor: default;
}
.listing-confirmation {
  position: fixed;
  inset: 0;
  margin: auto;
  width: min(23rem, calc(100% - 2rem));
  padding: 1.25rem;
  border: 1px solid var(--color-border);
  border-radius: 12px;
  background: #fbfcfa;
  color: inherit;
  box-shadow: 0 12px 36px rgb(24 42 32 / 20%);
}
.listing-confirmation::backdrop {
  background: rgb(26 43 34 / 30%);
}
.listing-confirmation h2 {
  font-size: 1.1rem;
}
#listing-confirm-description {
  margin: 0.55rem 0 1rem;
  overflow-wrap: anywhere;
  font-size: 0.875rem;
  color: var(--color-muted);
}
.confirmation-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 0.4rem;
}
.confirmation-cancel {
  color: var(--color-muted);
}
.confirmation-cancel:hover {
  background: #edf1e9;
}
.confirmation-submit {
  color: #264838;
  background: #e0ebe1;
}
.confirmation-submit:hover {
  background: #d2e2d5;
}
.action-notice-region {
  position: fixed;
  top: 5.5rem;
  left: 50%;
  transform: translateX(-50%);
  width: max-content;
  max-width: min(22rem, calc(100vw - 2.5rem));
  z-index: 20;
  pointer-events: none;
}
.action-notice {
  display: flex;
  align-items: flex-start;
  gap: 0.55rem;
  padding: 0.65rem 0.85rem;
  background: #f4faf4;
  color: #315848;
  border: 1px solid #d6e4d7;
  border-radius: 9px;
  box-shadow: 0 5px 18px rgb(24 42 32 / 13%);
  font-size: 0.875rem;
  overflow-wrap: anywhere;
}
.action-notice-error {
  color: #854939;
  border-color: #ecd9cf;
  background: #fcf5f0;
}
.action-notice :deep(svg) {
  flex: none;
}
</style>
