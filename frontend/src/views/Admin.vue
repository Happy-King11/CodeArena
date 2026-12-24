<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { get, post, page, nameOf, act, idEq, date, levels } from '@/api'
import { useData } from '@/composables/data'
import { useSession } from '@/stores/session'
import Pager from '@/components/Pager.vue'
import State from '@/components/State.vue'
import type { Row } from '@/types'
const s = useSession(),
  route = useRoute(),
  home = route.path === '/admin',
  users = route.path === '/admin/users'
const type = users ? '用户' : '题目',
  base = users ? '/user' : '/question',
  keyword = ref(''),
  current = ref(1),
  form = ref<Row>(),
  saving = ref(false)
const cards = [
  ['今日访问（估计）', '/admin'],
  ['注册用户', '/admin/users'],
  ['题库总量', '/admin/questions'],
  ['待审题解', '/admin/community'],
  ['全部订单', '/admin/orders'],
]
const { data, busy, error, reload } = useData(async () => {
  if (home) {
    const counts = await Promise.all([
      get('/user/stats/uv'),
      ...['/user/list/page', '/question/list/page', '/forum/post/pending', '/mall/order/admin/list'].map(
        async (url) => (await page(url, { pageSize: 1 })).total,
      ),
    ])
    return { counts }
  }
  return page(base + '/list/page', {
    current: current.value,
    [users ? 'userName' : 'title']: keyword.value,
    sortField: 'id',
    sortOrder: 'descend',
  })
}, {} as Row)
function go(n = 1) {
  current.value = n
  reload()
}
const roles: Record<string, string> = { user: '普通用户', admin: '管理员', ban: '已封禁' }
function parse(v: any, defaultVal: any) {
  return v ? (typeof v === 'string' ? JSON.parse(v) : v) : defaultVal
}
function edit(id?: any) {
  act(async () => {
    const v = id ? await get(base + '/get', { id }) : {}
    form.value = users
      ? {
          id,
          userAccount: v.userAccount,
          userName: v.userName,
          userRole: v.userRole || 'user',
          userAvatar: v.userAvatar,
          userProfile: v.userProfile,
        }
      : {
          id,
          title: v.title,
          content: v.content,
          answer: v.answer,
          difficulty: v.difficulty || 1,
          tags: parse(v.tags, []).join(','),
          judgeConfig: parse(v.judgeConfig, { timeLimit: 2000, memoryLimit: 262144 }),
          judgeCase: parse(v.judgeCase, [{ input: '', output: '' }]),
        }
    window.scrollTo(0, 0)
  })
}
onMounted(() => {
  if (route.params.id) edit(route.params.id)
})
function save() {
  const f = form.value!
  if (users && f.id && !confirm('确认更新此账号的资料及角色？')) return
  saving.value = true
  act(async () => {
    const d = { ...f }
    if (!users)
      d.tags = d.tags
        .split(/[,，]/)
        .map((x: string) => x.trim())
        .filter(Boolean)
    if (!(await post(base + (f.id ? '/update' : '/add'), d))) throw Error('未能保存')
    form.value = undefined
    go()
  }, '保存成功').finally(() => (saving.value = false))
}
function remove(id: any) {
  if (confirm('确认删除该' + type + '？删除后将无法从列表访问。'))
    act(async () => {
      if (!(await post(base + '/delete', { id }))) throw Error('删除未完成')
      go()
    }, '已删除')
}
</script>
<template>
  <div v-if="home">
    <h1>运营概览</h1>
    <State :busy="busy" :error="error" @retry="reload"
      ><div class="grid grid-cols-2 lg:grid-cols-3 gap-4">
        <RouterLink v-for="([label, path], i) in cards" :key="label" :to="path" class="panel"
          ><b class="metric">{{ data.counts?.[i] }}</b
          >{{ label }}</RouterLink
        >
      </div></State
    >
  </div>
  <template v-else
    ><div class="toolbar">
      <h1>{{ type }}管理</h1>
      <button class="btn" @click="edit()">新增{{ type }}</button>
    </div>
    <form v-if="form" class="panel stack mb-6" @submit.prevent="save">
      <h2>{{ form.id ? '编辑' : '新增' }}{{ type }}</h2>
      <template v-if="users"
        ><label
          >账号<input required minlength="4" :disabled="!!form.id" v-model.trim="form.userAccount" /></label
        ><label v-if="!form.id"
          >初始密码<input
            type="password"
            minlength="8"
            autocomplete="new-password"
            v-model="form.userPassword"
            required /></label
        ><label>昵称<input v-model.trim="form.userName" required /></label
        ><label
          >角色<select v-model="form.userRole" :disabled="idEq(form.id, s.user?.id)">
            <option v-for="(label, key) in roles" :key="key" :value="key">{{ label }}</option>
          </select></label
        ><label>头像网址<input type="url" v-model.trim="form.userAvatar" /></label
        ><label v-if="form.id">简介<textarea v-model="form.userProfile" /></label
      ></template>
      <template v-else
        ><label>标题<input required v-model.trim="form.title" maxlength="80" /></label
        ><label>题目描述<textarea required v-model.trim="form.content" maxlength="8192" /></label>
        <div class="toolbar">
          <label
            >难度<select v-model="form.difficulty">
              <option v-for="i in 3" :key="i" :value="i">{{ levels[i] }}</option>
            </select></label
          ><label>标签（逗号分隔）<input v-model="form.tags" /></label>
          <label
            >时间限制（ms）<input
              type="number"
              min="1"
              v-model.number="form.judgeConfig.timeLimit"
              required /></label
          ><label
            >内存限制（KB）<input
              type="number"
              min="1"
              v-model.number="form.judgeConfig.memoryLimit"
              required
          /></label>
        </div>
        <label>参考答案<textarea v-model="form.answer" /></label>
        <h3>隐藏测试用例</h3>
        <div class="toolbar" v-for="(c, i) in form.judgeCase" :key="i">
          <label class="grow">输入 {{ Number(i) + 1 }}<textarea v-model="c.input" /></label
          ><label class="grow">预期输出<textarea v-model="c.output" /></label
          ><button
            type="button"
            class="red"
            :disabled="form.judgeCase.length < 2"
            @click="form.judgeCase.splice(i, 1)"
          >
            移除
          </button>
        </div>
        <button type="button" class="secondary" @click="form.judgeCase.push({ input: '', output: '' })">
          增加用例
        </button></template
      >
      <div class="toolbar">
        <button class="btn" :disabled="saving">保存</button
        ><button type="button" class="secondary" @click="form = undefined">取消</button>
      </div>
    </form>
    <section class="panel">
      <form class="toolbar" @submit.prevent="go()">
        <input
          type="search"
          v-model.trim="keyword"
          :placeholder="users ? '搜索昵称' : '搜索题目标题'"
        /><button class="secondary">查询</button>
      </form>
      <State :busy="busy" :error="error" :empty="!data.records?.length" @retry="reload"
        ><div class="scroll">
          <table>
            <thead>
              <tr>
                <th>{{ users ? '账号' : '题号' }}</th>
                <th>{{ users ? '昵称' : '标题' }}</th>
                <th>{{ users ? '角色' : '难度' }}</th>
                <th>创建时间</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="v in data.records" :key="v.id">
                <td>{{ users ? v.userAccount : v.id }}</td>
                <td>{{ users ? nameOf(v) : v.title }}</td>
                <td>{{ users ? roles[v.userRole] : levels[v.difficulty] }}</td>
                <td>{{ date(v.createTime) }}</td>
                <td>
                  <button class="textlink" @click="edit(v.id)">编辑</button
                  ><button v-if="!users || !idEq(v.id, s.user?.id)" class="red" @click="remove(v.id)">
                    删除
                  </button>
                </td>
              </tr>
            </tbody>
          </table>
        </div></State
      ><Pager :total="data.total" :current="current" @change="go" /></section
  ></template>
</template>
