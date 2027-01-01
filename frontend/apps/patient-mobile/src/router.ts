import { createRouter, createWebHistory } from 'vue-router'
import LoginView from './views/LoginView.vue'
import TodayView from './views/TodayView.vue'
import TaskView from './views/TaskView.vue'
import HistoryView from './views/HistoryView.vue'
import { loadPatientSession } from './session'

export const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/login',
      name: 'login',
      component: LoginView,
      meta: { public: true }
    },
    {
      path: '/',
      name: 'today',
      component: TodayView
    },
    {
      path: '/tasks/:taskId',
      name: 'task',
      component: TaskView,
      props: true
    },
    {
      path: '/history',
      name: 'history',
      component: HistoryView
    },
    {
      path: '/:pathMatch(.*)*',
      redirect: '/'
    }
  ]
})

router.beforeEach(async (to) => {
  let me = null
  try {
    me = await loadPatientSession()
  } catch {
    me = null
  }

  if (to.path === '/login') {
    if (me?.actorType === 'PATIENT') {
      return { path: '/' }
    }
    return true
  }

  if (!me) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }

  if (me.actorType !== 'PATIENT') {
    return { path: '/login', query: { reason: 'staff' } }
  }

  return true
})
