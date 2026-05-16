import { createRouter, createWebHistory } from 'vue-router'
import ChatView from '../views/ChatView.vue'
import AgentView from '../views/AgentView.vue'

const routes = [
  { path: '/', redirect: '/chat' },
  { path: '/chat', name: 'Chat', component: ChatView },
  { path: '/agent', name: 'Agent', component: AgentView }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

export default router
