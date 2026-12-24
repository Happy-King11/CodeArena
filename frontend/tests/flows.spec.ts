import { test, expect, type Page } from '@playwright/test'
import { randomUUID } from 'node:crypto'
const password = randomUUID()
const isolated =
  process.env.CODEARENA_ISOLATED === 'yes' && process.env.CODEARENA_URL === 'http://127.0.0.1:18101/api'
function button(p: Page, name: string) {
  return p.getByRole('button', { name, exact: true })
}
async function login(p: Page, admin = false) {
  p.on('pageerror', (e) => console.error('page error', e.message))
  p.on('response', async (resp) => {
    if (new URL(resp.url()).pathname.startsWith('/api/') && !resp.url().includes('get/login')) {
      const body = await resp.json().catch(() => null)
      if (body && body.code !== 0) console.log(resp.status(), new URL(resp.url()).pathname, body?.message)
    }
  })
  await p.goto(admin ? '/login' : '/register')
  await p
    .locator('input[autocomplete=username]')
    .fill(admin ? process.env.CODEARENA_ADMIN_ACCOUNT! : 'web' + randomUUID().slice(0, 10))
  await p
    .locator('input[type=password]')
    .first()
    .fill(admin ? process.env.CODEARENA_ADMIN_PASSWORD! : password)
  if (!admin) await p.locator('input[type=password]').last().fill(password)
  await button(p, admin ? '登录' : '注册并登录').click()
  await expect(button(p, '账号菜单')).toBeVisible()
}
test('访客首页与响应式布局', async ({ page: p }) => {
  await p.goto('/')
  for (const width of [1440, 1280, 768, 390]) {
    await p.setViewportSize({ width, height: 950 })
    await expect(p.getByRole('heading', { name: '用代码，突破自我' })).toBeVisible()
    expect(await p.evaluate(() => document.documentElement.scrollWidth)).toBe(width)
  }
  await p.emulateMedia({ reducedMotion: 'reduce' })
  await button(p, '切换示例对话').click()
  await expect(p.getByText('如何判断边界情况？')).toBeVisible()
})
test.describe('隔离测试环境', () => {
  test.skip(!isolated, '在仓库根目录运行 python backend/tests/integration.py --web')
  test('注册、读题、模拟判题、历史记录与角色隔离', async ({ page: p }) => {
    await login(p)
    await p.goto('/problems')
    await p.getByText('两数之和', { exact: true }).click()
    await expect(p.locator('.monaco-editor').first()).toBeVisible({ timeout: 30000 })
    await expect(p.getByText(/模拟判题环境/)).toBeVisible()
    await p.locator('.monaco-editor .view-lines').first().click()
    await p.keyboard.press('Control+a')
    await p.keyboard.type('sum')
    await button(p, '提交代码').click()
    await expect(p.getByText('Accepted', { exact: true })).toBeVisible({ timeout: 30000 })
    await p.locator('.monaco-editor .view-lines').first().click()
    await p.keyboard.press('Control+a')
    await p.keyboard.type('bad')
    await button(p, '提交代码').click()
    await expect(p.getByText('Wrong Answer', { exact: true })).toBeVisible({ timeout: 30000 })
    await button(p, '收藏').click()
    await expect(button(p, '已收藏')).toBeVisible()
    await p.goto('/submissions')
    await expect(p.getByText('Accepted', { exact: true })).toBeVisible()
    await p.goto('/me')
    await expect(p.getByLabel('每日提交热力图')).toBeVisible()
    await p.goto('/settings')
    await p.getByLabel('昵称').fill('训练选手')
    await button(p, '保存资料').click()
    await expect(p.getByRole('heading', { name: '训练选手' })).toBeVisible()
    await p.goto('/admin')
    await expect(p.getByRole('heading', { name: '没有访问权限' })).toBeVisible()
  })
  test('题解发布、管理端审核和消息推送', async ({ page: p, browser }) => {
    const admin = await browser.newPage()
    await login(p)
    await p.goto('/community/new?questionId=101')
    await p.getByLabel('标题').fill('浏览器测试题解')
    await p.getByLabel('正文').fill('题解测试内容')
    await button(p, '提交审核').click()
    await p.waitForURL('**/community')
    await login(admin, true)
    await admin.goto('/admin/community')
    await button(admin, '通过').first().click()
    await expect(admin.getByText('审核结果已保存')).toBeVisible()
    await admin.goto('/community')
    await admin.getByText('浏览器测试题解').first().click()
    await admin.getByPlaceholder('写下你的想法').fill('已阅读')
    await button(admin, '发布评论').click()
    await expect(admin.getByText('已阅读', { exact: true })).toBeVisible()
    await expect(p.locator('.notification b')).toBeVisible()
    await admin.close()
  })
  test('积分、商品与管理查询', async ({ page: p, browser }) => {
    await login(p)
    await p.goto('/points')
    await button(p, '每日签到').click()
    await expect(p.getByText('签到成功')).toBeVisible()
    await p.goto('/mall/products/201')
    await button(p, '加入购物车').click()
    await expect(p.getByText('购物车已更新')).toBeVisible()
    await p.goto('/cart')
    await button(p, '全部结算').click()
    await expect(p.getByText('积分不足')).toBeVisible()
    await p.goto('/mall/seckill')
    await expect(p.getByRole('heading', { name: '限时秒杀' })).toBeVisible()
    const admin = await browser.newPage()
    await login(admin, true)
    for (const [path, text] of [
      ['/admin', '注册用户'],
      ['/admin/users', 'testadmin'],
      ['/admin/questions', '两数之和'],
      ['/admin/products', '算法勋章'],
      ['/admin/orders', '订单明细'],
    ]) {
      await admin.goto(path)
      await expect(admin.getByText(text, { exact: false }).first()).toBeVisible()
    }
    await admin.getByText('订单明细').first().click()
    await expect(admin.getByText(/积分 ×/).first()).toBeVisible()
    await admin.goto('/admin/products')
    admin.on('dialog', (d) => d.accept())
    const item = admin.locator('article').filter({ hasText: 'hidden' })
    await item.getByRole('button', { name: '下架', exact: true }).click()
    await admin.getByLabel('销售状态').selectOption({ label: '已下架' })
    await item.getByRole('button', { name: '重新上架' }).click()
    await expect(item).toHaveCount(0)
    await admin.goto('/admin/seckill')
    await button(admin, '预热库存').first().click()
    await expect(admin.getByText('预热完成')).toBeVisible()
    await p.goto('/mall/seckill')
    await button(p, '立即抢兑').first().click()
    await expect(p.getByText(/兑换成功 · 查看订单/)).toBeVisible()
    await admin.close()
  })
})
