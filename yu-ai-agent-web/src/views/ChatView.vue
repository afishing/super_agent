<template>
  <div class="chat-view">
    <!-- 左侧会话列表 -->
    <aside class="sidebar">
      <div class="sidebar-header">
        <h3>对话列表</h3>
        <button class="new-chat-btn" @click="createNewChat">+ 新建</button>
      </div>
      <div class="chat-list">
        <div
          v-for="chat in chatList"
          :key="chat.id"
          class="chat-item"
          :class="{ active: chat.id === currentChatId }"
          @click="switchChat(chat.id)"
        >
          <span class="chat-icon">💬</span>
          <span class="chat-name">{{ chat.name }}</span>
          <button class="delete-btn" title="删除对话" @click.stop="deleteChat(chat.id)">×</button>
        </div>
      </div>
    </aside>

    <!-- 右侧对话区域 -->
    <section class="chat-main">
      <div class="messages-container" ref="messagesContainer">
        <div v-if="messages.length === 0" class="empty-state">
          <div class="empty-icon">💕</div>
          <h3>开始你的恋爱咨询</h3>
          <p>向 AI 恋爱大师提问，获取专业的恋爱建议</p>
        </div>
        <ChatMessage v-for="(msg, idx) in messages" :key="idx" :msg="msg" />
        <!-- 加载中 -->
        <div v-if="isLoading" class="message-wrapper ai-message">
          <div class="avatar">💕</div>
          <div class="bubble ai-bubble">
            <div class="typing-indicator">
              <span></span>
              <span></span>
              <span></span>
            </div>
          </div>
        </div>
      </div>

      <!-- 底部输入框 -->
      <div class="input-area">
        <div class="input-wrapper">
          <input
            v-model="inputMessage"
            type="text"
            placeholder="输入你的问题..."
            @keyup.enter="sendMessage"
            :disabled="isLoading"
          />
          <button class="send-btn" @click="sendMessage" :disabled="isLoading || !inputMessage.trim()">
            发送
          </button>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
import { ref, nextTick, onMounted } from 'vue'
import ChatMessage from '../components/ChatMessage.vue'

const chatList = ref([])
const currentChatId = ref('')
const messages = ref([])
const inputMessage = ref('')
const isLoading = ref(false)
const messagesContainer = ref(null)

// 启动时拉取会话列表；为空则本地生成一个默认会话，等首条消息发送时后端懒创建
onMounted(async () => {
  await loadSessions()
  if (chatList.value.length > 0) {
    await switchChat(chatList.value[0].id)
  } else {
    const id = nextLocalChatId()
    chatList.value.push({ id, name: '对话 ' + extractIndex(id) })
    currentChatId.value = id
    messages.value = []
  }
})

async function loadSessions() {
  try {
    const res = await fetch('/api/chat/sessions')
    const json = await res.json()
    const list = (json && json.data) || []
    chatList.value = list.map(s => ({ id: s.chatId, name: s.name }))
  } catch (e) {
    console.error('[sessions] load failed:', e)
    chatList.value = []
  }
}

function nextLocalChatId() {
  // 取现有 chatList 中最大序号 + 1，避免与后端已有会话 id 冲突
  let max = 0
  for (const c of chatList.value) {
    const n = extractIndex(c.id)
    if (n > max) max = n
  }
  return 'chat_' + (max + 1)
}

function extractIndex(chatId) {
  const m = /chat_(\d+)/.exec(chatId || '')
  return m ? parseInt(m[1], 10) : 0
}

async function createNewChat() {
  const id = nextLocalChatId()
  const name = '对话 ' + extractIndex(id)
  // 后端创建会话记录，避免未发消息时刷新丢失
  try {
    await fetch('/api/chat/sessions', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ chatId: id, name })
    })
  } catch (e) {
    console.error('[sessions] create failed:', e)
  }
  chatList.value.unshift({ id, name })
  currentChatId.value = id
  messages.value = []
  await nextTick()
  scrollToBottom()
}

async function switchChat(chatId) {
  currentChatId.value = chatId
  // 从后端拉取该会话的历史消息
  try {
    const res = await fetch(`/api/chat/sessions/${chatId}/messages`)
    const json = await res.json()
    const list = (json && json.data) || []
    messages.value = list.map(m => ({ role: m.role, content: m.content }))
  } catch (e) {
    console.error('[messages] load failed:', e)
    messages.value = []
  }
  await nextTick()
  scrollToBottom()
}

async function deleteChat(chatId) {
  if (!confirm('确定删除该对话及全部消息记录吗？')) return
  try {
    await fetch(`/api/chat/sessions/${chatId}`, { method: 'DELETE' })
  } catch (e) {
    console.error('[sessions] delete failed:', e)
  }
  chatList.value = chatList.value.filter(c => c.id !== chatId)
  if (currentChatId.value === chatId) {
    if (chatList.value.length > 0) {
      await switchChat(chatList.value[0].id)
    } else {
      const id = nextLocalChatId()
      chatList.value.push({ id, name: '对话 ' + extractIndex(id) })
      currentChatId.value = id
      messages.value = []
    }
  }
}

function scrollToBottom() {
  if (messagesContainer.value) {
    messagesContainer.value.scrollTop = messagesContainer.value.scrollHeight
  }
}

async function sendMessage() {
  const text = inputMessage.value.trim()
  if (!text || isLoading.value) return

  // 添加用户消息
  messages.value.push({ role: 'user', content: text })
  inputMessage.value = ''
  isLoading.value = true
  await nextTick()
  scrollToBottom()

  // 创建 AI 回复占位
  // 注意：必须从 messages.value 重新取出 push 后的引用，Vue 3 才会走 reactive proxy；
  // 直接修改原始 plain object 引用会绕过响应式，导致 chunk 能收到但视图不刷新。
  messages.value.push({ role: 'ai', content: '' })
  const aiMessage = messages.value[messages.value.length - 1]

  // SSE 流式请求
  const url = `/api/chat/stream?message=${encodeURIComponent(text)}&chatId=${currentChatId.value}`
  const eventSource = new EventSource(url)

  eventSource.onmessage = (event) => {
    isLoading.value = false
    aiMessage.content += event.data
    nextTick(scrollToBottom)
  }

  eventSource.onerror = (err) => {
    // 已成功收到内容 → 视为后端流正常结束。浏览器原生 EventSource 在服务端
    // 关闭连接后会触发 onerror 并尝试重连，必须主动 close 阻止重连
    if (aiMessage.content) {
      isLoading.value = false
      eventSource.close()
      // 消息发送成功 → 刷新会话列表顺序（后端 updated_at 已被 touch）
      loadSessions()
      return
    }
    console.error('[SSE] error:', err)
    console.error('[SSE] readyState:', eventSource.readyState, '(0=CONNECTING,1=OPEN,2=CLOSED)')
    isLoading.value = false
    eventSource.close()
    if (!aiMessage.content) {
      aiMessage.content = '抱歉，连接出现问题，请稍后再试。'
    }
  }
}
</script>

<style scoped>
.chat-view {
  display: flex;
  height: calc(100vh - 60px);
}

/* 侧边栏 */
.sidebar {
  width: 260px;
  background: #fff;
  border-right: 1px solid #e8e8e8;
  display: flex;
  flex-direction: column;
}

.sidebar-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px;
  border-bottom: 1px solid #f0f0f0;
}

.sidebar-header h3 {
  font-size: 15px;
  font-weight: 600;
  color: #333;
}

.new-chat-btn {
  padding: 6px 14px;
  font-size: 13px;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  color: #fff;
  border-radius: 16px;
  transition: opacity 0.2s;
}

.new-chat-btn:hover {
  opacity: 0.85;
}

.chat-list {
  flex: 1;
  overflow-y: auto;
  padding: 8px;
}

.chat-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px 14px;
  border-radius: 10px;
  cursor: pointer;
  transition: background 0.2s;
  margin-bottom: 4px;
  position: relative;
}

.chat-item .delete-btn {
  margin-left: auto;
  width: 22px;
  height: 22px;
  line-height: 18px;
  border-radius: 50%;
  font-size: 18px;
  color: #999;
  background: transparent;
  opacity: 0;
  transition: opacity 0.2s, background 0.2s, color 0.2s;
  flex-shrink: 0;
}

.chat-item:hover .delete-btn {
  opacity: 1;
}

.chat-item .delete-btn:hover {
  background: #ffe1e1;
  color: #e54848;
}

.chat-item:hover {
  background: #f5f7fa;
}

.chat-item.active {
  background: #eef2ff;
}

.chat-icon {
  font-size: 16px;
}

.chat-name {
  font-size: 14px;
  color: #333;
}

/* 主聊天区 */
.chat-main {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.messages-container {
  flex: 1;
  overflow-y: auto;
  padding: 24px;
}

.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 100%;
  color: #999;
}

.empty-icon {
  font-size: 64px;
  margin-bottom: 16px;
}

.empty-state h3 {
  font-size: 20px;
  color: #555;
  margin-bottom: 8px;
}

.empty-state p {
  font-size: 14px;
  color: #999;
}

/* 加载中气泡 */
.message-wrapper {
  display: flex;
  gap: 12px;
  margin-bottom: 16px;
  align-items: flex-start;
}

.ai-message {
  flex-direction: row;
}

.avatar {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 20px;
  flex-shrink: 0;
  background: #f0f0f0;
}

.bubble {
  padding: 12px 16px;
  border-radius: 16px;
}

.ai-bubble {
  background: #fff;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.06);
  border-top-left-radius: 4px;
}

/* 输入区域 */
.input-area {
  padding: 16px 24px;
  background: #fff;
  border-top: 1px solid #f0f0f0;
}

.input-wrapper {
  display: flex;
  gap: 12px;
  max-width: 800px;
  margin: 0 auto;
}

.input-wrapper input {
  flex: 1;
  padding: 12px 18px;
  font-size: 14px;
  border: 2px solid #e8e8e8;
  border-radius: 24px;
  transition: border-color 0.3s;
  background: #f9f9f9;
}

.input-wrapper input:focus {
  border-color: #667eea;
  background: #fff;
}

.send-btn {
  padding: 12px 24px;
  font-size: 14px;
  font-weight: 500;
  color: #fff;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  border-radius: 24px;
  transition: opacity 0.2s;
}

.send-btn:hover:not(:disabled) {
  opacity: 0.85;
}
</style>
