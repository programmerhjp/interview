import { createApp } from 'vue'
import { Button as VanButton, Cell as VanCell, CellGroup as VanCellGroup } from 'vant'
import 'vant/lib/index.css'
import App from './App.vue'
import { router } from './router'

createApp(App)
  .use(VanButton)
  .use(VanCell)
  .use(VanCellGroup)
  .use(router)
  .mount('#app')
