<script setup lang="ts">
import { ref, reactive, defineAsyncComponent, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useSession } from '@/stores/session'
import { act, post, get, send, idEq, nameOf, date } from '@/api'
import { useData } from '@/composables/data'
import State from '@/components/State.vue'
import type { Row, Id } from '@/types'
const Calendar = defineAsyncComponent(() => import('@/components/Calendar.vue'))
const s = useSession(),
  route = useRoute(),
  router = useRouter(),
  id = route.params.id || s.user!.id,
  own = idEq(id, s.user!.id)
const settings = route.path === '/settings',
  messages = route.path === '/messages'
const form = reactive({
  userName: s.user!.userName || '',
  userAvatar: s.user!.userAvatar || '',
  userProfile: s.user!.userProfile || '',
})
const tab = ref('关注')
const { data, busy, error, reload } = useData(async () => {
  if (settings) return {}
  if (messages) {
    await s.inbox()
    return {}
  }
  const [profile, following, fans, mine, common] = await Promise.all([
    get('/user/profile', { userId: id }),
    get('/user/follow/list', { userId: id, fans: false }),
    get('/user/follow/list', { userId: id, fans: true }),
    own ? [] : get('/user/follow/list', { userId: s.user!.id, fans: false }),
    own ? [] : get('/user/follow/common', { userId: id }),
  ])
  return { ...profile, following, followers: fans, common, followed: mine.some((x: Id) => idEq(x, id)) }
}, {} as Row)
const people = computed(() =>
  tab.value === '关注'
    ? data.value.following
    : tab.value === '粉丝'
      ? data.value.followers
      : data.value.common,
)
function follow() {
  act(async () => {
    await send('/user/follow/do', { followId: id, active: !data.value.followed })
    await reload()
  })
}
function save() {
  act(async () => {
    await post('/user/update/my', form)
    await s.restore()
    await router.push('/me')
  }, '资料已保存')
}
function read(mid: Id) {
  act(async () => {
    await send('/user/message/read', { id: mid })
    await s.inbox()
  })
}
</script>
<template>
  <form v-if="settings" class="panel narrow stack" @submit.prevent="save">
    <h1>编辑资料</h1>
    <label>昵称<input v-model.trim="form.userName" maxlength="64" required /></label
    ><label>头像网址<input v-model.trim="form.userAvatar" type="url" placeholder="https://" /></label
    ><label>个人简介<textarea v-model.trim="form.userProfile" maxlength="500" /></label
    ><button class="btn">保存资料</button>
  </form>
  <section v-else-if="messages" class="panel">
    <div class="toolbar">
      <h1>消息中心</h1>
      <button class="secondary" @click="reload">刷新</button>
    </div>
    <State :busy="busy" :error="error" :empty="!s.messages.length" hint="还没有消息" @retry="reload"
      ><article class="row item" v-for="m in s.messages" :key="m.id">
        <div>
          <p>{{ m.content }}</p>
          <span class="muted">{{ date(m.createTime) }}</span>
        </div>
        <button class="textlink" v-if="!m.isRead" @click="read(m.id)">标为已读</button
        ><span v-else class="muted">已读</span>
      </article></State
    >
  </section>
  <State v-else :busy="busy" :error="error" @retry="reload"
    ><div class="split">
      <div class="stack">
        <section class="panel">
          <div class="toolbar">
            <img
              v-if="/^https?:/.test(data.user?.userAvatar)"
              class="avatar"
              :src="data.user.userAvatar"
              referrerpolicy="no-referrer"
              alt=""
            /><i v-else class="avatar">{{ nameOf(data.user)[0] }}</i>
            <h1>{{ nameOf(data.user) }}</h1>
            <RouterLink v-if="own" to="/settings" class="secondary">编辑资料</RouterLink
            ><button v-else class="btn" @click="follow">{{ data.followed ? '取消关注' : '关注' }}</button>
          </div>
          <p class="prose">{{ data.user?.userProfile || '暂未填写个人简介' }}</p>
          <div class="row mt-6">
            <div>
              <b class="metric">{{ data.solved }}</b>已通过
            </div>
            <div>
              <b class="metric">{{ data.submissions }}</b>累计提交
            </div>
            <div>
              <b class="metric">{{ data.streak }}</b>连续签到
            </div>
            <div>
              <b class="metric">{{ data.fans }}</b>粉丝
            </div>
          </div>
        </section>
        <section class="panel">
          <div class="toolbar">
            <h2>提交日历</h2>
            <RouterLink v-if="own" class="textlink" to="/submissions">查看提交记录</RouterLink>
          </div>
          <Calendar :rows="data.calendar || []" />
          <p v-if="!data.calendar?.length" class="muted">暂无提交记录</p>
        </section>
      </div>
      <section class="panel">
        <RouterLink class="textlink" :to="'/community?userId=' + id">查看发布的帖子 →</RouterLink>
        <div class="tabs mt-5">
          <button
            v-for="v in own ? ['关注', '粉丝'] : ['关注', '粉丝', '共同关注']"
            :key="v"
            :class="{ active: tab === v }"
            @click="tab = v"
          >
            {{ v }}
          </button>
        </div>
        <RouterLink class="item block" v-for="x in people" :key="x" :to="'/users/' + x"
          >选手 #{{ x }}</RouterLink
        >
        <p v-if="!people?.length" class="muted">暂无记录</p>
      </section>
    </div></State
  >
</template>
