<script setup lang="ts">
import { ref } from 'vue'
import { ApiError } from '../api/http'
import { getSystemStatus, type SystemStatus } from '../api/system'
import AppIcon from '../components/AppIcon.vue'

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
    errorMessage.value = error instanceof ApiError ? error.message : '发生未知错误，请重试'
    requestId.value = error instanceof ApiError ? error.requestId : null
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="container interior-page narrow-page">
    <div class="page-heading">
      <p class="eyebrow">DEVELOPMENT / CONNECTION</p>
      <h1>系统连接检查</h1>
      <p>检查前端代理、后端接口和数据库的真实连接状态。</p>
    </div>
    <section class="surface connection-card" :aria-busy="loading">
      <span class="aside-icon"><AppIcon name="shield" :size="25" /></span>
      <h2>确认每一环，都已连接</h2>
      <p class="muted">此处调用真实接口，不使用页面示例数据。</p>
      <button class="button button-primary" type="button" :disabled="loading" @click="checkSystem">
        {{ loading ? '检查中…' : '检查连接' }}<AppIcon name="arrow" :size="17" />
      </button>
      <div aria-live="polite">
        <dl v-if="status" class="connection-results">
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
      <div v-if="errorMessage" class="notice notice-error" role="alert">
        <div>
          <p>{{ errorMessage }}</p>
          <p v-if="requestId" class="request-id">请求编号：{{ requestId }}</p>
        </div>
      </div>
    </section>
  </div>
</template>
