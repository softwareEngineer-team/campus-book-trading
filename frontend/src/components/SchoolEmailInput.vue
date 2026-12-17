<script setup lang="ts">
import { computed, ref } from 'vue'

const email = defineModel<string>({ required: true })
const focused = ref(false)
// 仅用于输入提示，登录使用完整地址，注册资格由后端判定。
const domain = '@tongji.edu.cn'
const suggestion = computed(() => {
  const match = /^([^@\s]+)(@[^@\s]*)?$/.exec(email.value)
  if (!match) return ''
  const prefix = match[1]!
  const typed = email.value.slice(prefix.length).toLowerCase()
  if (!domain.startsWith(typed) || typed === domain || prefix.length + domain.length > 254)
    return ''
  return prefix + domain
})

function complete() {
  if (suggestion.value) email.value = suggestion.value
}
</script>

<template>
  <div class="field">
    <label for="school-email">学校邮箱</label>
    <div class="email-field">
      <input
        id="school-email"
        v-model="email"
        type="email"
        name="email"
        required
        maxlength="254"
        autocomplete="username"
        placeholder="请输入完整学校邮箱"
        @focus="focused = true"
        @blur="focused = false"
        @keydown.tab.exact="complete"
      />
      <div v-if="focused && suggestion" class="email-completion">
        <span aria-hidden="true">{{ email }}</span>
        <button
          class="email-suggestion"
          type="button"
          tabindex="-1"
          :aria-label="`补全为 ${suggestion}`"
          @mousedown.prevent
          @click="complete"
        >
          {{ suggestion.slice(email.length) }}
        </button>
      </div>
    </div>
  </div>
</template>
