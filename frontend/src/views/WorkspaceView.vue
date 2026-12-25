<script setup lang="ts">
import { ref, watch } from 'vue'
import { getReport, getReports, violationLabels, type Report } from '../api/reports'

const rows = ref<Report[]>([])
const selected = ref<Report>()
const page = ref(1)
const total = ref(0)
const loading = ref(false)
const error = ref('')
let request = 0

watch(
  page,
  async () => {
    const current = ++request
    selected.value = undefined
    loading.value = true
    error.value = ''
    try {
      const result = await getReports(page.value)
      if (request === current) {
        rows.value = result.items
        total.value = result.total
      }
    } catch (cause) {
      if (request === current) error.value = cause instanceof Error ? cause.message : '查询失败'
    } finally {
      if (request === current) loading.value = false
    }
  },
  { immediate: true },
)

async function detail(id: number) {
  const current = ++request
  error.value = ''
  selected.value = undefined
  try {
    const report = await getReport(id)
    if (request === current) selected.value = report
  } catch (cause) {
    if (request === current) error.value = cause instanceof Error ? cause.message : '查询失败'
  }
}
</script>

<template>
  <main class="container interior-page">
    <h1>我的举报</h1>
    <p v-if="loading" role="status">正在加载举报…</p>
    <p v-if="error" role="alert" class="notice notice-error">{{ error }}</p>
    <template v-if="!loading">
      <p v-if="!error && rows.length === 0">暂无举报记录</p>
      <ul v-if="rows.length">
        <li v-for="row in rows" :key="row.id">
          <button class="button button-secondary" @click="detail(row.id)">
            查看举报 #{{ row.id }}
          </button>
          {{ violationLabels[row.violationType] }} ·
          {{ row.status === 'PENDING' ? '待处理' : '已处理' }}
        </li>
      </ul>
      <button v-if="page > 1" class="button button-secondary" @click="page--">上一页</button>
      <button v-if="page * 12 < total" class="button button-secondary" @click="page++">
        下一页
      </button>
    </template>
    <section v-if="selected" class="surface">
      <h2>举报 #{{ selected.id }}</h2>
      <p>
        {{ violationLabels[selected.violationType] }} ·
        {{ selected.status === 'PENDING' ? '待处理' : '已处理' }}
      </p>
      <p>{{ selected.reason }}</p>
      <p v-if="selected.result">
        {{ selected.result === 'SUBSTANTIATED' ? '举报属实' : '举报不属实' }}
      </p>
      <p v-if="selected.resolutionNote">{{ selected.resolutionNote }}</p>
    </section>
  </main>
</template>
