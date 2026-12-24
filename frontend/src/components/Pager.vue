<script setup lang="ts">
defineProps<{ total: number; current: number }>()
defineEmits<{ change: [n: number] }>()
</script>
<template>
  <div class="pager" v-if="total > 10">
    <button :disabled="current <= 1" @click="$emit('change', current - 1)">上一页</button>{{ current }} /
    {{ Math.ceil(total / 10)
    }}<button :disabled="current * 10 >= total" @click="$emit('change', current + 1)">下一页</button>
  </div>
</template>
