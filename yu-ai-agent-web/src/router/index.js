import { createRouter, createWebHistory } from 'vue-router'
import HomeView from '../views/HomeView.vue'
import ChatView from '../views/ChatView.vue'
import AgentView from '../views/AgentView.vue'
import VisionView from '../views/VisionView.vue'

const routes = [
  { path: '/', name: 'Home', component: HomeView },
  { path: '/chat', name: 'Chat', component: ChatView },
  { path: '/agent', name: 'Agent', component: AgentView },
  { path: '/vision', name: 'Vision', component: VisionView }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

export default router
