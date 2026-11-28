import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import 'element-plus/dist/index.css'

import App from './App.vue'
import router from './router'
import './styles/main.css'

const app = createApp(App)

app.use(createPinia())
app.use(router)
// 全量引入 Element Plus：本项目页面不多，按需引入带来的构建配置复杂度不划算
app.use(ElementPlus, { locale: zhCn })

app.mount('#app')