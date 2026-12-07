<script setup lang="ts">
import { RouterLink } from 'vue-router'
import EmptyState from '../components/EmptyState.vue'
</script>

<template>
  <div class="container interior-page">
    <EmptyState
      title="这一页，暂时没有找到"
      description="页面地址可能已变化，回到校园书架继续看看吧。"
      ><RouterLink to="/" class="button button-primary">返回教材广场</RouterLink></EmptyState
    >
  </div>
</template>
