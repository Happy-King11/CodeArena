import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { get, post, toast } from '@/api'
import type { Row, User } from '@/types'
export const useSession = defineStore('session', () => {
  const user = ref<User | null>(null),
    messages = ref<Row[]>([]),
    ready = ref(false)
  const admin = computed(() => user.value?.userRole === 'admin')
  const unread = computed(() => messages.value.filter((m) => !m.isRead).length)
  let ws: WebSocket | undefined,
    timer: number,
    version = 0
  async function inbox() {
    const v = version
    const list = await get<Row[]>('/user/message/list')
    if (v === version) messages.value = list
  }
  function connect() {
    if (!user.value) return
    const socket = new WebSocket(
      (location.protocol === 'https:' ? 'wss://' : 'ws://') + location.host + '/api/user/ws',
    )
    ws = socket
    const update = () => inbox().catch(() => {})
    socket.onopen = update
    socket.onmessage = () => {
      if (ws === socket) {
        update()
        toast('收到新消息')
      }
    }
    socket.onclose = () => {
      if (ws === socket) timer = window.setTimeout(connect, 6000)
    }
  }
  function reset() {
    version++
    clearTimeout(timer)
    const s = ws
    ws = undefined
    s?.close()
    user.value = null
    messages.value = []
  }
  function start(u: User) {
    reset()
    user.value = u
    connect()
    inbox().catch(() => {})
  }
  async function restore() {
    try {
      start(await get<User>('/user/get/login'))
    } catch {
      reset()
    } finally {
      ready.value = true
    }
  }
  async function login(form: Row) {
    start(await post<User>('/user/login', form))
  }
  async function logout() {
    await post('/user/logout')
    reset()
  }
  return { user, ready, admin, unread, messages, inbox, login, logout, restore, reset }
})
