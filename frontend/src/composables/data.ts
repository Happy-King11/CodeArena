import { ref, shallowRef, onMounted, onUnmounted } from 'vue'
import { errorText, page } from '@/api'
import type { Row } from '@/types'
export function useData<T>(loader: () => Promise<T>, initial: T) {
  const data = shallowRef<T>(initial),
    busy = ref(false),
    error = ref('')
  let serial = 0
  async function reload() {
    const n = ++serial
    busy.value = true
    error.value = ''
    try {
      let next = await loader()
      if (n === serial) data.value = next
    } catch (e) {
      if (n === serial) error.value = errorText(e)
    } finally {
      if (n === serial) busy.value = false
    }
  }
  onMounted(reload)
  onUnmounted(() => serial++)
  return { data, busy, error, reload }
}
export function usePage(url: string, query: Row = {}) {
  const current = ref(1)
  const state = useData(() => page(url, { ...query, current: current.value }), {
    records: [],
    total: 0,
    current: 1,
    size: 10,
  })
  function go(n = 1) {
    current.value = n
    return state.reload()
  }
  return { ...state, current, go }
}
