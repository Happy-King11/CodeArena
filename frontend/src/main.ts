import { createApp } from 'vue'
import { createPinia } from 'pinia'
import '@fontsource-variable/plus-jakarta-sans'
import './styles/theme.css'
import App from './App.vue'
import router from './router'
import { useSession } from './stores/session'
const app = createApp(App)
app.use(createPinia())
const session = useSession()
window.addEventListener('expired', () => {
  if (session.user) {
    session.reset()
    if (router.currentRoute.value.meta.requiresLogin) router.replace('/login')
  }
})
app.use(router).mount('#app')
