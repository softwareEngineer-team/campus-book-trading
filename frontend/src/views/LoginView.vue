<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'

const localTesting =
  import.meta.env.DEV && ['localhost', '127.0.0.1', '[::1]'].includes(window.location.hostname)
const mode = ref<'login' | 'register'>('login')
const form = reactive({ email: '', password: '', username: '', code: '' })
const message = ref('')
const busy = ref(false)
const router = useRouter()
watch(mode, () => {
  message.value = ''
})
async function submitForm() {
  if (busy.value) return
  if (
    localTesting &&
    mode.value === 'login' &&
    form.email.trim() === 'listing-browser-test@local.invalid'
  ) {
    busy.value = true
    message.value = '正在登录测试账号…'
    try {
      const response = await fetch('/__local/listing-login', {
        method: 'POST',
        headers: { Authorization: 'Basic ' + btoa(form.email.trim() + ':' + form.password) },
      })
      if (response.status === 204) {
        await router.replace('/publish')
        return
      }
      message.value =
        response.status === 401
          ? '测试账号或密码错误。'
          : '本地测试登录失败，请确认后端和 PostgreSQL 已启动。'
    } catch {
      message.value = '本地测试登录失败，请检查输入和服务状态。'
    } finally {
      busy.value = false
    }
    return
  }
  message.value = '表单格式校验通过。当前为页面参考，尚未接入账号接口，未创建账号或登录会话。'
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
        {{
          mode === 'login' ? '用邮箱登录，继续你的校园书页。' : '使用学校邮箱，开启教材的下一程。'
        }}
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
          @click="mode = 'register'"
        >
          注册
        </button>
      </div>
      <form class="auth-form" @submit.prevent="submitForm">
        <label class="field"
          >学校邮箱<input
            v-model="form.email"
            type="email"
            required
            maxlength="254"
            autocomplete="email"
            placeholder="请输入学校邮箱" /></label
        ><label v-if="mode === 'register'" class="field"
          >用户名<input
            v-model="form.username"
            required
            minlength="2"
            maxlength="20"
            autocomplete="nickname"
            placeholder="2～20个字符" /></label
        ><label v-if="mode === 'register'" class="field"
          >邮箱验证码<span class="input-with-action"
            ><input
              v-model="form.code"
              required
              inputmode="numeric"
              pattern="[0-9]{6}"
              maxlength="6"
              autocomplete="one-time-code"
              placeholder="6位验证码"
            /><button type="button" disabled>发送待接入</button></span
          ></label
        ><label class="field"
          >密码<input
            v-model="form.password"
            type="password"
            required
            minlength="6"
            maxlength="64"
            :autocomplete="mode === 'login' ? 'current-password' : 'new-password'"
            placeholder="6～64个字符" /></label
        ><button type="submit" class="button button-primary button-block" :disabled="busy">
          {{
            localTesting && mode === 'login'
              ? '登录'
              : mode === 'login'
                ? '预览登录表单'
                : '预览注册表单'
          }}<AppIcon name="arrow" :size="17" />
        </button>
        <p v-if="message" class="notice" role="status">{{ message }}</p>
      </form>
      <p v-if="localTesting" class="form-preview-note">本地开发可使用教材测试账号登录。</p>
      <p class="form-preview-note">
        <AppIcon name="info" :size="15" />表单样式参考，暂不提交账号信息。
      </p>
    </section>
  </div>
</template>
