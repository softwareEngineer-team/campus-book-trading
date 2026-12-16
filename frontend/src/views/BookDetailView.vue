<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import BookCover from '../components/BookCover.vue'
import { conditionLabels, demoBooks, statusLabels } from '../data/demo'
import { useAuthStore } from '../stores/auth'
const auth = useAuthStore()
const route = useRoute()
const book = computed(() => demoBooks.find((item) => item.id === Number(route.params.id)))
</script>

<template>
  <div class="container interior-page">
    <RouterLink class="back-link" to="/"><AppIcon name="back" :size="16" />返回教材广场</RouterLink>
    <div v-if="book" class="detail-layout">
      <div class="detail-cover">
        <BookCover :book="book" />
        <p>封面为样式示意，正式发布使用教材实物照片。</p>
      </div>
      <section class="detail-info">
        <p class="eyebrow">BOOK DETAILS / 教材详情参考</p>
        <div class="detail-title-row">
          <h1>{{ book.title }}</h1>
          <span class="badge" :class="book.status === 'ON_SALE' ? 'badge-green' : 'badge-amber'">{{
            statusLabels[book.status]
          }}</span>
        </div>
        <p class="detail-author">{{ book.author }} · {{ book.publisher }}</p>
        <p class="detail-price">
          <small>¥</small>{{ Number(book.price).toFixed(2) }}<span>线下交付及付款</span>
        </p>
        <dl class="detail-facts">
          <div>
            <dt>教材版本</dt>
            <dd>{{ book.edition || '未填写' }}</dd>
          </div>
          <div>
            <dt>教材成色</dt>
            <dd>{{ conditionLabels[book.condition] }}</dd>
          </div>
          <div>
            <dt>适用课程</dt>
            <dd>{{ book.course || '未填写' }}</dd>
          </div>
          <div>
            <dt>发布同学</dt>
            <dd>{{ book.seller }}</dd>
          </div>
        </dl>
        <h2>关于这本教材</h2>
        <p class="detail-description">{{ book.description }}</p>
        <div class="notice">
          <AppIcon name="info" :size="18" /><span
            >当前为示例详情，不会创建真实预约。预约确认后，双方可沟通线下交接。</span
          >
        </div>
        <RouterLink
          v-if="book.status === 'ON_SALE' && !auth.user"
          :to="{ name: 'login', query: { redirect: route.fullPath } }"
          class="button button-primary"
          >登录查看详情</RouterLink
        >
        <button v-else class="button button-primary" disabled>
          {{ book.status === 'RESERVED' ? '已被预约' : '预约购买 · 待接入' }}
        </button>
      </section>
    </div>
    <section v-else class="empty-state">
      <AppIcon name="book" :size="32" />
      <h1>没有找到这本教材</h1>
      <p>教材链接可能有误，请返回广场查看。</p>
      <RouterLink class="button button-primary" to="/">返回教材广场</RouterLink>
    </section>
  </div>
</template>
