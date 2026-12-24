<template>
  <section class="panel narrow">
    <h1>{{ $route.path === '/forbidden' ? '没有访问权限' : '页面不存在' }}</h1>
    <RouterLink to="/" class="btn">返回首页</RouterLink>
  </section>
</template>
