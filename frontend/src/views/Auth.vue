<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowRight, ShieldCheck } from 'lucide-vue-next'
import { useSession } from '@/stores/session'
import { post, errorText } from '@/api'
const s = useSession(),
  r = useRoute(),
  router = useRouter(),
  register = r.path === '/register'
const form = reactive({ userAccount: '', userPassword: '', checkPassword: '' }),
  error = ref(''),
  busy = ref(false)
async function submit() {
  if (register && form.checkPassword !== form.userPassword) {
    error.value = '两次密码输入不一致'
    return
  }
  busy.value = true
  error.value = ''
  try {
    if (register) await post('/user/register', form)
    await s.login({ userAccount: form.userAccount, userPassword: form.userPassword })
    const target = String(r.query.next || '')
    await router.replace(/^\/(?![\/\\])/.test(target) ? target : s.admin ? '/admin' : '/')
  } catch (e) {
    error.value = errorText(e)
  } finally {
    busy.value = false
  }
}
</script>
<template>
  <section class="panel narrow auth">
    <ShieldCheck class="blue" :size="42" />
    <h1>{{ register ? '创建账号' : '欢迎回来' }}</h1>
    <p>{{ register ? '加入 CodeArena，开始你的第一道挑战。' : '登录 CodeArena，继续上次的练习。' }}</p>
    <form @submit.prevent="submit" class="stack">
      <label
        >账号<input
          required
          minlength="4"
          v-model.trim="form.userAccount"
          placeholder="至少 4 个字符"
          autocomplete="username"
      /></label>
      <label
        >密码<input
          required
          type="password"
          minlength="8"
          v-model="form.userPassword"
          placeholder="至少 8 个字符"
          :autocomplete="register ? 'new-password' : 'current-password'"
      /></label>
      <label v-if="register"
        >确认密码<input required type="password" v-model="form.checkPassword" autocomplete="new-password"
      /></label>
      <p v-if="error" class="red" role="alert">{{ error }}</p>
      <button class="btn" :disabled="busy">
        {{ busy ? '请稍候…' : register ? '注册并登录' : '登录' }}<ArrowRight />
      </button>
    </form>
    <RouterLink class="textlink" :to="{ path: register ? '/login' : '/register', query: r.query }">{{
      register ? '已有账号？去登录' : '还没有账号？免费注册'
    }}</RouterLink>
  </section>
</template>
