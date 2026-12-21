<script setup lang="ts">
import { ref, watch, onUnmounted } from 'vue'
import BookCard from './BookCard.vue'
import { getPricing, type PricingResult } from '../api/listings'
const props = defineProps<{ title?: string; publisher?: string }>()
const title = ref(props.title ?? ''),
  publisher = ref(props.publisher ?? ''),
  page = ref(1),
  data = ref<PricingResult | null>(null),
  error = ref(''),
  loading = ref(false)
let request = 0
watch(
  () => [props.title, props.publisher],
  () => {
    title.value = props.title ?? ''
    publisher.value = props.publisher ?? ''
    data.value = null
    ++request
    loading.value = false
  },
)
watch([title, publisher], () => {
  data.value = null
  ++request
  loading.value = false
})
async function load(next = 1) {
  const current = ++request
  page.value = next
  loading.value = true
  error.value = ''
  data.value = null
  try {
    const result = await getPricing(
      new URLSearchParams({
        title: title.value,
        publisher: publisher.value,
        page: String(next),
        size: '12',
      }),
    )
    if (current === request) data.value = result
  } catch (e) {
    if (current === request) error.value = e instanceof Error ? e.message : '查询失败'
  } finally {
    if (current === request) loading.value = false
  }
}
onUnmounted(() => {
  ++request
})
</script>
<template>
  <section class="pricing-reference">
    <h2>教材定价参考</h2>
    <p>登录后，按教材名称和出版社查询其他同学的在售教材；不限制版本和成色。</p>
    <form class="surface form-grid pricing-search" @submit.prevent="load()">
      <label class="field">教材名称<input v-model="title" required maxlength="100" /></label
      ><label class="field">出版社<input v-model="publisher" required maxlength="100" /></label
      ><button class="button button-primary" :disabled="loading">查询参考</button>
    </form>
    <p v-if="loading" role="status">正在查询…</p>
    <p v-if="error" class="notice notice-error" role="alert">{{ error }}</p>
    <template v-if="data"
      ><p v-if="!data.count">暂无参考教材，不影响发布。</p>
      <template v-else>
        <p class="pricing-count">找到 {{ data.count }} 本其他同学发布的在售教材</p>
        <dl class="pricing-stats">
          <div>
            <dt>最低价</dt>
            <dd>¥{{ Number(data.minimum).toFixed(2) }}</dd>
          </div>
          <div>
            <dt>最高价</dt>
            <dd>¥{{ Number(data.maximum).toFixed(2) }}</dd>
          </div>
          <div>
            <dt>平均价</dt>
            <dd>¥{{ Number(data.average).toFixed(2) }}</dd>
          </div>
        </dl>
      </template>
      <div class="book-grid">
        <BookCard v-for="book in data.items" :key="book.id" :book="book" />
      </div>
      <nav v-if="data.count > 12" class="pagination" aria-label="定价参考分页">
        <button
          class="button button-secondary button-small"
          :disabled="page <= 1"
          @click="load(page - 1)"
        >
          上一页
        </button>
        第 {{ page }} 页
        <button
          class="button button-secondary button-small"
          :disabled="page * 12 >= data.count"
          @click="load(page + 1)"
        >
          下一页
        </button>
      </nav></template
    >
  </section>
</template>
