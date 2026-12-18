<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import BookCard from '../components/BookCard.vue'
import EmptyState from '../components/EmptyState.vue'
import { demoBooks } from '../data/demo'

const props = defineProps<{ section: 'listings' | 'reports' }>()
const filter = ref('全部')
watch(
  () => props.section,
  () => {
    filter.value = '全部'
  },
)
const config = computed(
  () =>
    ({
      listings: {
        eyebrow: 'MY BOOKSHELF',
        title: '我的教材',
        description: '每一本分享出去的书，都是知识的又一次出发。',
        tabs: ['全部', '在售', '已预约', '已售出', '已下架'],
      },
      reports: {
        eyebrow: 'MY REPORTS',
        title: '我的举报',
        description: '一起维护一个真实、友善的校园书架。',
        tabs: ['全部', '待处理', '已处理'],
      },
    })[props.section],
)
const myBooks = computed(() =>
  demoBooks.filter(
    (book) =>
      book.seller === '林同学' &&
      (filter.value === '全部' || (filter.value === '在售' && book.status === 'ON_SALE')),
  ),
)
</script>

<template>
  <div class="container interior-page">
    <div class="page-heading heading-with-action">
      <div>
        <p class="eyebrow">{{ config.eyebrow }}</p>
        <h1>{{ config.title }}</h1>
        <p>{{ config.description }}</p>
      </div>
      <RouterLink v-if="section === 'listings'" to="/publish" class="button button-primary"
        ><AppIcon name="plus" :size="17" />发布教材</RouterLink
      >
    </div>
    <div class="notice preview-notice">
      <AppIcon name="info" :size="18" /><span
        >个人中心页面参考，以下为示例内容，与当前登录账号及数据库无关。</span
      >
    </div>
    <div class="tabs workspace-tabs" aria-label="记录状态筛选">
      <button
        v-for="tab in config.tabs"
        :key="tab"
        type="button"
        :class="{ active: filter === tab }"
        :aria-pressed="filter === tab"
        @click="filter = tab"
      >
        {{ tab }}
      </button>
    </div>
    <template v-if="section === 'listings'"
      ><div v-if="myBooks.length" class="book-grid">
        <BookCard v-for="book in myBooks" :key="book.id" :book="book" />
      </div>
      <EmptyState v-else title="这里还没有教材" description="发布一本闲置教材，让它遇见下一位读者。"
        ><RouterLink to="/publish" class="button button-secondary"
          >去发布教材</RouterLink
        ></EmptyState
      ></template
    >
    <EmptyState
      v-else
      title="暂无举报记录"
      description="遇到虚假教材或违规交易，可在教材或预约详情页提交举报。"
      icon="shield"
      ><RouterLink to="/" class="button button-secondary">返回教材广场</RouterLink></EmptyState
    >
  </div>
</template>
