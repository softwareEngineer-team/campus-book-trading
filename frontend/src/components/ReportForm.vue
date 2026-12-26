<script setup lang="ts">
import { computed, ref } from 'vue'
import { ApiError } from '../api/http'
import { listingViolations, submitReport, userViolations, type ReportTarget } from '../api/reports'

const props = defineProps<{ target: ReportTarget; label: string }>()
const options = computed(() =>
  props.target.targetType === 'LISTING' ? listingViolations : userViolations,
)
const open = ref(false)
const busy = ref(false)
const violation = ref('')
const reason = ref('')
const error = ref('')
const submitted = ref(false)

async function submit() {
  if (busy.value || !violation.value || !reason.value.trim()) return
  busy.value = true
  error.value = ''
  try {
    await submitReport(props.target, violation.value, reason.value.trim())
    submitted.value = true
    open.value = false
  } catch (cause) {
    error.value =
      cause instanceof ApiError && cause.status === 409
        ? '你已提交过对此对象的举报，正在等待处理。'
        : cause instanceof Error
          ? cause.message
          : '举报提交失败，请重试。'
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <div>
    <p v-if="submitted" role="status">
      举报已提交，<RouterLink to="/me/reports">查看我的举报</RouterLink>。
    </p>
    <button v-else-if="!open" type="button" class="button button-secondary" @click="open = true">
      {{ label }}
    </button>
    <form v-if="open" class="report-form" @submit.prevent="submit">
      <label
        >违规类型
        <select v-model="violation" required :disabled="busy">
          <option value="" disabled>请选择</option>
          <option v-for="(name, code) in options" :key="code" :value="code">{{ name }}</option>
        </select>
      </label>
      <label
        >具体原因
        <textarea v-model="reason" required maxlength="1000" rows="3" :disabled="busy"></textarea>
      </label>
      <p v-if="error" role="alert" class="notice notice-error">{{ error }}</p>
      <div>
        <button class="button button-primary" :disabled="busy || !reason.trim()">提交举报</button>
        <button
          type="button"
          class="button button-secondary"
          :disabled="busy"
          @click="open = false"
        >
          取消
        </button>
      </div>
    </form>
  </div>
</template>

<style scoped>
.report-form,
label {
  display: grid;
  gap: 0.5rem;
}
.report-form {
  margin-top: 0.75rem;
}
.report-form button + button {
  margin-left: 0.5rem;
}
</style>
