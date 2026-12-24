<script setup lang="ts">
defineProps<{ busy?: boolean; error?: string; empty?: boolean; hint?: string }>()
defineEmits(['retry'])
</script>
<template>
  <div v-if="busy || error || empty" class="state" role="status">
    {{ busy ? '加载中…' : error || hint || '暂无记录' }}
    <button v-if="error && !busy" class="textlink" @click="$emit('retry')">重试</button>
  </div>
  <slot v-else />
</template>
