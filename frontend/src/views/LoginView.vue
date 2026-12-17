<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import SchoolEmailInput from '../components/SchoolEmailInput.vue'
import { useAuthStore } from '../stores/auth'
import { ApiError } from '../api/http'
import { loginDestination } from '../router'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()
const mode = ref<'login' | 'register'>('login')
const email = ref('')
const password = ref('')
const visible = ref(false)
const submitting = ref(false)
const message = ref('')
watch(mode, () => {
  message.value = ''
  password.value = ''
  visible.value = false
})

async function login() {
  if (submitting.value) return
  submitting.value = true
  message.value = ''
  try {
    await auth.login(email.value, password.value)
    password.value = ''
    await router.replace(loginDestination(route.query.redirect))
  } catch (error) {
    if (!(error instanceof ApiError)) throw error
    message.value = error.message
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="container auth-page">
    <section class="auth-story">
      <p class="eyebrow">HELLO, FELLOW READER</p>
      <h1>同一座校园，<br />下一位读者。</h1>
      <p>让书架上暂时闲下来的知识，<br />继续陪伴另一段求学时光。</p>
      <div class="auth-quote">
        <AppIcon name="book" :size="28" />
        <blockquote>翻开的不只是一本旧书，<br />也是一次新的开始。</blockquote>
        <span>拾页 · 校园教材循环计划</span>
      </div>
    </section>
    <section class="surface auth-card">
      <p class="eyebrow">WELCOME TO SHIYE</p>
      <h2>{{ mode === 'login' ? '欢迎回来' : '认识一下，新同学' }}</h2>
      <p class="muted">
        {{ mode === 'login' ? '使用注册邮箱和拾页密码登录。' : '注册将使用学号开头的同济邮箱。' }}
      </p>
      <div class="tabs auth-tabs" aria-label="账号表单切换">
        <button
          type="button"
          :class="{ active: mode === 'login' }"
          :aria-pressed="mode === 'login'"
          @click="mode = 'login'"
        >
          登录</button
        ><button
          type="button"
          :class="{ active: mode === 'register' }"
          :aria-pressed="mode === 'register'"
          :disabled="submitting"
          @click="mode = 'register'"
        >
          注册
        </button>
      </div>
      <form v-if="mode === 'login'" class="auth-form" @submit.prevent="login">
        <SchoolEmailInput v-model="email" />
        <div class="field">
          <label for="login-password">密码</label>
          <div class="password-field">
            <input
              id="login-password"
              v-model="password"
              :type="visible ? 'text' : 'password'"
              required
              minlength="6"
              maxlength="64"
              autocomplete="current-password"
              placeholder="请输入拾页密码"
            />
            <button
              type="button"
              :aria-label="visible ? '隐藏密码' : '显示密码'"
              aria-controls="login-password"
              @click="visible = !visible"
            >
              <AppIcon :name="visible ? 'eyeOff' : 'eye'" :size="19" />
            </button>
          </div>
        </div>
        <p v-if="message" class="notice notice-error" role="alert">{{ message }}</p>
        <button type="submit" class="button button-primary button-block" :disabled="submitting">
          {{ submitting ? '正在登录…' : '登录' }}<AppIcon name="arrow" :size="17" />
        </button>
      </form>
      <p v-else class="notice" role="status">
        <AppIcon name="info" :size="16" />邮箱验证暂未开放，暂时无法注册新账号。
      </p>
    </section>
  </div>
</template>
