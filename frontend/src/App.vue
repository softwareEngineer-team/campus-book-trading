<script setup lang="ts">
import { ref, watch } from 'vue'
import { RouterLink, RouterView, useRoute } from 'vue-router'
import AppIcon from './components/AppIcon.vue'

const route = useRoute()
const menuOpen = ref(false)
watch(
  () => route.fullPath,
  () => {
    menuOpen.value = false
  },
)
const navigation = [
  { to: '/', label: '教材广场' },
  { to: '/me/listings', label: '我的教材' },
  { to: '/me/reservations', label: '我的预约' },
  { to: '/me/reports', label: '我的举报' },
]
</script>

<template>
  <div class="app-shell">
    <header class="site-header">
      <div class="container header-inner">
        <RouterLink to="/" class="brand" aria-label="拾页，返回教材广场"
          ><span class="brand-mark"><AppIcon name="book" :size="24" /></span
          ><span class="brand-wordmark">拾页<span>校园二手教材</span></span></RouterLink
        >
        <nav class="desktop-navigation" aria-label="主导航">
          <RouterLink v-for="item in navigation" :key="item.to" :to="item.to">{{
            item.label
          }}</RouterLink>
        </nav>
        <div class="header-actions">
          <RouterLink to="/login" class="login-link"
            ><AppIcon name="user" :size="17" /><span>登录 / 注册</span></RouterLink
          ><RouterLink to="/publish" class="button button-primary button-small"
            ><AppIcon name="plus" :size="17" />发布教材</RouterLink
          ><button
            class="icon-button mobile-menu-button"
            type="button"
            aria-label="切换导航菜单"
            aria-controls="mobile-navigation"
            :aria-expanded="menuOpen"
            @click="menuOpen = !menuOpen"
          >
            <AppIcon :name="menuOpen ? 'close' : 'filter'" />
          </button>
        </div>
      </div>
      <nav v-if="menuOpen" id="mobile-navigation" class="mobile-navigation" aria-label="移动端导航">
        <RouterLink v-for="item in navigation" :key="item.to" :to="item.to">{{
          item.label
        }}</RouterLink>
      </nav>
    </header>
    <main id="main-content" class="site-main"><RouterView /></main>
    <footer class="site-footer">
      <div class="container footer-inner">
        <div>
          <RouterLink to="/" class="footer-brand">拾页 <span>SHIYE</span></RouterLink>
          <p>让知识流转，让好书再出发。</p>
        </div>
        <div class="footer-right">
          <span>校园内交易 · 线下交接付款</span>
          <nav aria-label="参考与工具">
            <RouterLink to="/reference">组件与样式参考</RouterLink
            ><RouterLink to="/system/status">系统连接检查</RouterLink>
          </nav>
        </div>
      </div>
    </footer>
  </div>
</template>
