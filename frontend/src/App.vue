<script setup lang="ts">
import { ref } from 'vue'
import { ApiError } from './api/http'
import { getSystemStatus, type SystemStatus } from './api/system'

const loading = ref(false)
const status = ref<SystemStatus | null>(null)
const errorMessage = ref('')
const requestId = ref<string | null>(null)

async function checkSystem() {
  loading.value = true
  status.value = null
  errorMessage.value = ''
  requestId.value = null

  try {
    status.value = await getSystemStatus()
  } catch (error) {
    if (error instanceof ApiError) {
      errorMessage.value = error.message
      requestId.value = error.requestId
    } else {
      errorMessage.value = '发生未知错误，请重试'
    }
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <main class="page">
    <header>
      <h1>You did it!</h1>
      <p>校园图书交易平台 · 开发环境验证</p>
    </header>

    <section class="card" :aria-busy="loading">
      <h2>系统连接检查</h2>
      <p class="description">
        检查前端是否能够通过后端接口访问数据库。
      </p>

      <button type="button" :disabled="loading" @click="checkSystem">
        {{ loading ? '检查中…' : '检查连接' }}
      </button>

      <div aria-live="polite">
        <dl v-if="status" class="status">
          <div>
            <dt>后端状态</dt>
            <dd>{{ status.application }}</dd>
          </div>
          <div>
            <dt>数据库状态</dt>
            <dd>{{ status.database }}</dd>
          </div>
        </dl>
      </div>

      <div v-if="errorMessage" class="error" role="alert">
        <p>{{ errorMessage }}</p>
        <p v-if="requestId" class="request-id">
          请求编号：{{ requestId }}
        </p>
      </div>
    </section>
  </main>
</template>

<style scoped>
.page {
  max-width: 720px;
  margin: 64px auto;
  padding: 0 24px;
  color: #1f2937;
  font-family: system-ui, sans-serif;
}

header {
  margin-bottom: 32px;
}

header p,
.description {
  color: #64748b;
  line-height: 1.6;
}

.card {
  padding: 28px;
  border: 1px solid #e2e8f0;
  border-radius: 12px;
  background: #ffffff;
}

h2 {
  margin-top: 0;
}

button {
  padding: 10px 20px;
  border: 0;
  border-radius: 6px;
  background: #2563eb;
  color: #ffffff;
  font: inherit;
  cursor: pointer;
}

button:hover:not(:disabled) {
  background: #1d4ed8;
}

button:disabled {
  opacity: 0.6;
  cursor: wait;
}

.status {
  margin: 24px 0 0;
}

.status > div {
  display: flex;
  justify-content: space-between;
  gap: 24px;
  padding: 12px 0;
  border-bottom: 1px solid #e2e8f0;
}

.status dd {
  margin: 0;
  color: #15803d;
  font-weight: 600;
}

.error {
  margin-top: 20px;
  color: #b91c1c;
}

.request-id {
  font-size: 13px;
  overflow-wrap: anywhere;
}
</style>