import { createApp } from 'vue'
import Vant from 'vant'
import 'vant/lib/index.css'
import { configureApi } from '@followup/shared'
import App from './App.vue'
import { router } from './router'
import './styles.css'

configureApi({ loginPath: '/m/login' })

createApp(App)
  .use(Vant)
  .use(router)
  .mount('#app')
