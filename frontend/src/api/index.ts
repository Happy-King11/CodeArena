import axios from 'axios'
import JSONBig from 'json-bigint'
import { ref } from 'vue'
import type { Page, Row, Result } from '@/types'
const json = JSONBig({ storeAsString: true, protoAction: 'error', constructorAction: 'error' })
const http = axios.create({
  baseURL: '/api',
  withCredentials: true,
  timeout: 15000,
  transformResponse: [(raw) => (raw ? json.parse(raw) : null)],
})
export const notice = ref(''),
  failure = ref(false)
let timer: number
export function toast(message: string, bad = false) {
  notice.value = message
  failure.value = bad
  clearTimeout(timer)
  timer = window.setTimeout(() => (notice.value = ''), 3500)
}
export function errorText(e: unknown) {
  return e instanceof Error ? e.message : '操作未完成，请重试'
}
export async function act<T>(work: () => Promise<T>, success = '') {
  try {
    let x = await work()
    if (x === false) throw Error('状态已变化，请刷新确认')
    if (success) toast(success)
    return x
  } catch (e) {
    toast(errorText(e), true)
  }
}
async function request<T>(method: string, url: string, data?: unknown, params?: Row): Promise<T> {
  let result: Result<T>
  try {
    result = (await http.request({ method, url, data, params })).data
  } catch (e) {
    throw Error(
      axios.isAxiosError(e) && e.code === 'ECONNABORTED'
        ? '请求超时，请稍后重试'
        : '暂时无法连接服务，请检查网关后重试',
    )
  }
  if (result?.code === 40100 && url !== '/user/get/login') window.dispatchEvent(new Event('expired'))
  if (result?.code !== 0) throw Error(result?.message || '服务暂时不可用')
  return result.data
}
export const get = <T = any>(url: string, params?: Row) => request<T>('GET', url, undefined, params)
export const post = <T = any>(url: string, data?: unknown, params?: Row) =>
  request<T>('POST', url, data, params)
export const send = <T = any>(url: string, params: Row = {}) => post<T>(url, undefined, params)
export const page = <T = Row>(url: string, query: Row = {}) =>
  post<Page<T>>(url, { current: 1, pageSize: 10, ...query })
export const date = (v: any) => (v ? new Date(v).toLocaleString('zh-CN', { hour12: false }) : '—')
export const levels = ['未分级', '简单', '中等', '困难']
export const idEq = (a: unknown, b: unknown) => a != null && String(a) === String(b)
export const nameOf = (u?: Row | null) => u?.userName || '选手 ' + String(u?.id || '').slice(-5)
