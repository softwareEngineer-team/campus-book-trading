<script setup lang="ts">
withDefaults(defineProps<{ tone?: 'green' | 'amber' | 'blue' | 'neutral' | 'red' }>(), {
  tone: 'neutral',
})
</script>

<template>
  <span class="badge" :class="`badge-${tone}`"><slot /></span>
</template>
