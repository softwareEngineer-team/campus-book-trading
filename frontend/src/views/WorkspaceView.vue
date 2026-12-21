<script setup lang="ts">
import EmptyState from '../components/EmptyState.vue'
defineProps<{ section: 'reports' }>()
</script>
<template><div class="container interior-page"><h1>我的举报</h1>
<EmptyState title="举报功能尚未接入" description="当前未提供举报记录查询。" />
</div></template>
