<script setup lang="ts">
import { computed, ref, onMounted } from 'vue'
import {
  ArrowRight,
  ArrowUpRight,
  CodeXml,
  Braces,
  Trophy,
  BookOpen,
  MessagesSquare,
  Gift,
  ChartNoAxesCombined,
  CalendarDays,
  Sparkles,
  Flame,
  Target,
  Medal,
  ChevronRight,
  Send,
  Mail,
  Users,
  Share2,
} from 'lucide-vue-next'
import Logo from '@/components/Logo.vue'
import Peak from '@/components/Peak.vue'
import { useSession } from '@/stores/session'
import { get, page, levels, nameOf, act, toast } from '@/api'
import type { Row } from '@/types'
const session = useSession(),
  daily = ref<Row>(),
  stats = ref<Row>(),
  total = ref(0),
  failed = ref(false)
const features = [
  {
    icon: BookOpen,
    title: '精选题库',
    text: '按难度和标签挑选挑战，在编辑器中直接提交代码。',
    link: '/problems',
  },
  {
    icon: MessagesSquare,
    title: '技术社区',
    text: '分享解题思路，在讨论中发现另一种写法。',
    link: '/community',
  },
  {
    icon: ChartNoAxesCombined,
    title: '训练记录',
    text: '回看提交结果，从练习日历中找到自己的节奏。',
    link: '/me',
  },
  { icon: Gift, title: '积分商城', text: '用签到和解题积累的积分，兑换喜欢的奖品。', link: '/mall' },
]
const steps = ['创建账号', '挑选题目', '编写代码', '提交评测', '分享题解']
const qa = [
  ['怎么寻找更快的解法？', '先看看数据规模，再想一想，哪些重复计算可以省去？'],
  ['如何判断边界情况？', '试试最小输入、重复元素和极值，逐个检查程序的输出。'],
]
const sample = ref(0)
const progress = computed(() => {
  if (!session.user)
    return [
      ['数组与字符串', 86],
      ['动态规划', 62],
      ['图与搜索', 38],
    ] as const
  const days = (stats.value?.calendar || []).filter(
    (x: Row) => Date.now() - Date.parse(x.dayDate) < 30 * 86400000,
  ).length
  return [
    [
      '题库完成度',
      total.value ? Math.min(100, Math.round(((stats.value?.solved || 0) * 100) / total.value)) : 0,
    ],
    ['近 30 天练习', Math.round((days / 30) * 100)],
    ['连续签到 7 天目标', Math.min(100, Math.round(((stats.value?.streak || 0) / 7) * 100))],
  ] as const
})
async function load() {
  failed.value = false
  get('/question/daily/get')
    .then((q) => (daily.value = q))
    .catch(() => {})
  if (session.user)
    try {
      const [profile, all] = await Promise.all([
        get('/user/profile', { userId: session.user.id }),
        page('/question/list/page/vo', { pageSize: 1 }),
      ])
      stats.value = profile
      total.value = all.total
    } catch {
      failed.value = true
    }
}
onMounted(load)
function share() {
  act(async () => {
    await navigator.clipboard.writeText(location.href)
    toast('首页链接已复制')
  })
}
</script>
<template>
  <div class="hero">
    <div class="dots" />
    <svg class="tracks" viewBox="0 0 1440 700" preserveAspectRatio="none" aria-hidden="true">
      <path
        v-for="i in 7"
        :key="i"
        :d="'M-40 ' + (320 + 18 * i) + ' Q145 ' + (490 + 13 * i) + ' 550 ' + (500 + 17 * i)"
        fill="none"
        stroke="#65adf9"
        opacity=".24"
      />
      <path
        v-for="i in 7"
        :key="i"
        :d="'M1480 ' + (295 + 18 * i) + ' Q1275 ' + (460 + 14 * i) + ' 900 ' + (530 + 12 * i)"
        fill="none"
        stroke="#ff937b"
        opacity=".23"
      />
    </svg>
    <div class="deco" aria-hidden="true">
      <div class="cap cap-blue"><CodeXml /></div>
      <div class="cap cap-red"><Braces /></div>
      <div class="gold-star">✦</div>
      <i class="ball" /><span class="spark">✦</span>
    </div>
    <section class="hero-text">
      <div class="kicker">
        <Trophy :size="16" fill="#ffd332" color="#b86b00" /> CODEARENA <em /> 编程竞技场
      </div>
      <h1>用代码，<span>突破自我</span></h1>
      <p>每天一道挑战，在实战中精进算法，在交流中收获灵感。</p>
      <div class="actions">
        <RouterLink to="/problems" class="btn">开始刷题 <ArrowRight /></RouterLink
        ><RouterLink :to="daily ? '/problems/' + daily.id : '/problems?daily=1'" class="secondary"
          ><CalendarDays />每日一题</RouterLink
        >
      </div>
    </section>
    <div class="preview">
      <div class="screen">
        <div class="screen-top">
          <div class="lights"><i /><i /><i /></div>
          <div class="center">
            <span class="tinylogo"><img src="/arena.svg" alt="" /></span> 我的训练空间
          </div>
          <span class="tag" v-if="!session.user">示例预览</span
          ><span v-else class="tag">{{ nameOf(session.user) }}</span>
        </div>
        <div class="dashboard">
          <section class="progress-card">
            <h3>
              <ChartNoAxesCombined />训练进度<RouterLink to="/me" aria-label="个人主页"
                ><ArrowUpRight
              /></RouterLink>
            </h3>
            <div v-if="failed" class="state">
              数据暂不可用 <button @click="load" class="textlink">重试</button>
            </div>
            <template v-else-if="!session.user || stats"
              ><div v-for="([label, n], i) in progress" :key="label" class="progress-line">
                <div class="row">
                  {{ label }}<b>{{ n }}%</b>
                </div>
                <div class="track">
                  <i :style="{ width: n + '%', background: ['#0066cc', '#ffd000', '#e63946'][i] }" />
                </div>
              </div>
              <div class="streak">
                <Flame color="#fc6621" fill="#ffad32" /> 连续签到 <b>{{ stats?.streak ?? 7 }} 天</b>
              </div></template
            >
            <p v-else>读取中…</p>
          </section>
          <section class="daily-card">
            <div class="daily-head">
              <h3><Target />每日挑战</h3>
              <span v-if="daily" class="difficulty">{{ levels[daily.difficulty] }}</span>
            </div>
            <h2>{{ daily?.title || '探索今日题库' }}</h2>
            <p>{{ daily?.tags?.join(' · ') || '选择一道题开始练习' }}</p>
            <Peak /><RouterLink
              class="round"
              :to="daily ? '/problems/' + daily.id : '/problems'"
              aria-label="打开每日挑战"
              ><ArrowRight
            /></RouterLink>
          </section>
          <section class="mentor">
            <h3><Sparkles />AI 导师<span class="tag">对话演示</span></h3>
            <div class="chat" :key="sample">
              <p class="ask">{{ qa[sample][0] }}</p>
              <div class="reply">
                <i>AI</i>
                <p>{{ qa[sample][1] }}</p>
              </div>
            </div>
            <button class="sample" @click="sample = 1 - sample">切换示例对话 <Send :size="16" /></button>
          </section>
        </div>
        <RouterLink class="stats-strip" to="/me" v-if="stats"
          ><b>已通过 {{ stats.solved }} 题</b><b>提交 {{ stats.submissions }} 次</b
          ><span>查看提交日历 <ChevronRight :size="16" /></span
        ></RouterLink>
      </div>
    </div>
  </div>
  <section class="section">
    <small>TRAINING HUB</small>
    <h2>你的编程训练场</h2>
    <div class="features">
      <RouterLink v-for="f in features" :key="f.title" :to="f.link"
        ><i><component :is="f.icon" /></i>
        <h3>{{ f.title }} <ArrowUpRight /></h3>
        <p>{{ f.text }}</p></RouterLink
      >
    </div>
  </section>
  <section class="section journey">
    <small>THE METHOD</small>
    <h2>从第一题开始</h2>
    <div class="timeline">
      <div v-for="(step, i) in steps" :key="step">
        <b>0{{ i + 1 }}</b>
        <h3>{{ step }}</h3>
      </div>
    </div>
  </section>
  <section class="section quote">
    <Trophy :size="68" fill="#ffd700" color="#e9aa00" />
    <blockquote>“今天多想通一个问题，<br />明天就多一种解法。”</blockquote>
    <div>
      <i><Medal /></i> CODEARENA · 训练寄语
    </div>
  </section>
  <footer>
    <Logo /><small>OLYMPIC SERIES</small><span>© {{ new Date().getFullYear() }} CODEARENA</span
    ><RouterLink to="/community" aria-label="技术社区"><Users /></RouterLink
    ><RouterLink to="/messages" aria-label="消息"><Mail /></RouterLink
    ><button aria-label="复制链接" @click="share"><Share2 /></button>
  </footer>
</template>
<style src="../styles/home.css"></style>
