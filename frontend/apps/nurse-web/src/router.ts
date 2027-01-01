import { createRouter, createWebHistory } from 'vue-router'
import StaffLayout from './layouts/StaffLayout.vue'
import LoginView from './views/LoginView.vue'
import DashboardView from './views/DashboardView.vue'
import EpisodesView from './views/EpisodesView.vue'
import EpisodeDetailView from './views/EpisodeDetailView.vue'
import { loadSession } from './session'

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
      component: StaffLayout,
      children: [
        {
          path: '',
          name: 'dashboard',
          component: DashboardView
        },
        {
          path: 'episodes',
          name: 'episodes',
          component: EpisodesView
        },
        {
          path: 'episodes/:episodeId',
          name: 'episode-detail',
          component: EpisodeDetailView,
          props: true
        }
      ]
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
    me = await loadSession()
  } catch {
    me = null
  }

  if (to.path === '/login') {
    if (me?.actorType === 'STAFF') {
      return { path: '/' }
    }
    return true
  }

  if (!me) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }

  if (me.actorType !== 'STAFF') {
    return { path: '/login', query: { reason: 'patient' } }
  }

  return true
})
