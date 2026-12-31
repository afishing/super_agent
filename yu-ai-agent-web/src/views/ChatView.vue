<template>
  <div class="chat-view">
    <!-- 左侧会话列表 -->
    <aside class="sidebar">
      <div class="sidebar-header">
        <h3>对话列表</h3>
        <button class="new-chat-btn" :disabled="!currentChatId || sessionBusy" @click="createNewChat">+ 新建</button>
      </div>
      <div class="chat-list">
        <div
          v-for="chat in chatList"
          :key="chat.id"
          class="chat-item"
          :class="{ active: chat.id === currentChatId }"
          @click="switchChat(chat.id)"
        >
          <button class="select-chat" :title="chat.name" type="button" :aria-pressed="chat.id === currentChatId">
            <span class="chat-icon" aria-hidden="true">💬</span>
            <span class="chat-name">{{ chat.name }}</span>
            <small v-if="drafts.has(chat.id)" class="draft-tag">草稿</small>
          </button>
          <button class="delete-btn" :disabled="sessionBusy" title="删除对话"
                  :aria-label="'删除对话 ' + chat.name" @click.stop="deleteChat(chat.id)">×</button>
        </div>
      </div>
    </aside>

    <!-- 右侧对话区域 -->
    <section class="chat-main">
      <header class="conversation-tools">
        <strong>{{ currentChatName }}</strong>
        <button type="button" class="find-toggle" ref="findToggle" :disabled="!canExport"
                :aria-expanded="finding" @click="toggleFind">查找消息</button>
        <button type="button" class="export-btn" :disabled="!canExport"
                title="只下载当前已显示的消息，不包含草稿" @click="exportMarkdown">
          导出 Markdown
        </button>
      </header>
      <div v-if="finding" class="find-panel" role="search" @keydown.esc.prevent="closeFind(true)">
        <input ref="findInput" v-model="query" type="search" aria-label="在当前对话中查找"
               placeholder="在当前对话中查找" @input="changeQuery" @keydown.enter.prevent="moveMatch($event.shiftKey ? -1 : 1)">
        <span class="find-count" role="status">{{ matches.length ? resultPosition + 1 : 0 }} / {{ matches.length }}</span>
        <button type="button" aria-label="上一条" :disabled="!matches.length" @click="moveMatch(-1)">↑</button>
        <button type="button" aria-label="下一条" :disabled="!matches.length" @click="moveMatch(1)">↓</button>
        <button type="button" aria-label="关闭查找" @click="closeFind(true)">×</button>
      </div>
      <p v-if="sessionError" role="alert" class="session-error">
        {{ sessionError }}
        <button v-if="!currentChatId" :disabled="sessionBusy" @click="openSessions">重试</button>
        <button v-else @click="sessionError = ''">知道了</button>
      </p>
      <div class="messages-container" ref="messagesContainer">
        <div v-if="loadingHistory || (!currentChatId && sessionBusy)" class="empty-state" role="status">正在加载历史消息…</div>
        <div v-else-if="historyError" class="empty-state" role="alert">
          <p>历史消息加载失败。</p>
          <button @click="switchChat(currentChatId)">重新加载</button>
        </div>
        <div v-else-if="currentChatId && messages.length === 0" class="empty-state">
          <div class="empty-icon">💕</div>
          <h3>开始你的恋爱咨询</h3>
          <p>向 AI 恋爱大师提问，获取专业的恋爱建议</p>
        </div>
        <ChatMessage v-for="(msg, idx) in messages" :key="idx" :msg="msg" :data-message-index="idx"
                     :class="{ 'found-current': matches[resultPosition] === idx }" />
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
            @keyup.enter="!$event.isComposing && sendMessage()"
            :disabled="!currentChatId || isLoading"
          />
          <button class="send-btn" @click="sendMessage" :disabled="!canSend">
            发送
          </button>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
import { ref, computed, nextTick, onMounted, onBeforeUnmount } from 'vue'
import ChatMessage from '../components/ChatMessage.vue'

const chatList = ref([])
const currentChatId = ref('')
const messages = ref([])
const inputMessage = ref('')
const isLoading = ref(false)
const messagesContainer = ref(null)
const drafts = ref(new Map())
const sessionBusy = ref(false)
const sessionError = ref('')
const finding = ref(false)
const query = ref('')
const findInput = ref(null)
const findToggle = ref(null)
const resultPosition = ref(0)
const matches = computed(() => {
  const keyword = query.value.trim().toLowerCase()
  if (!keyword) return []
  const hits = []
  messages.value.forEach((message, index) => {
    if (String(message.content ?? '').toLowerCase().includes(keyword)) hits.push(index)
  })
  return hits
})
const loadingHistory = ref(false)
const historyError = ref(false)
const streaming = ref(false)
const canSend = computed(() => Boolean(currentChatId.value && inputMessage.value.trim()) &&
  !loadingHistory.value && !historyError.value && !streaming.value)
const currentChatName = computed(() =>
  chatList.value.find(chat => chat.id === currentChatId.value)?.name || '当前对话')
const canExport = computed(() => Boolean(currentChatId.value && messages.value.length) &&
  !loadingHistory.value && !historyError.value && !streaming.value)

function closeFind(restoreFocus = false) {
  finding.value = false
  query.value = ''
  resultPosition.value = 0
  if (restoreFocus) nextTick(() => findToggle.value?.focus())
}

function toggleFind() {
  if (finding.value) return closeFind(true)
  finding.value = true
  nextTick(() => findInput.value?.focus())
}

function changeQuery(event) {
  if (event.isComposing) return
  resultPosition.value = 0
  nextTick(showMatch)
}

function moveMatch(delta) {
  const count = matches.value.length
  if (!count) return
  resultPosition.value = (resultPosition.value + delta + count) % count
  nextTick(showMatch)
}

function showMatch() {
  const index = matches.value[resultPosition.value]
  if (index === undefined) return
  messagesContainer.value?.querySelector('[data-message-index="' + index + '"]')
    ?.scrollIntoView({ block: 'center', inline: 'nearest' })
}

function exportMarkdown() {
  if (!canExport.value) return
  const title = currentChatName.value.replace(/\s+/g, ' ').trim()
  const lines = ['# ' + title.replace(/[\\*_#[\]<>!~]/g, symbol => '\\' + symbol), '']
  messages.value.forEach(({ role, content }, index) => {
    // 将原文保留在足够长的代码围栏内，避免把消息中的 HTML、远程图片当成文档标记。
    const text = String(content ?? '')
    const length = (text.match(/~+/g) || []).reduce((n, match) => Math.max(n, match.length + 1), 3)
    const fence = '~'.repeat(length)
    lines.push('## ' + (index + 1) + '. ' + (role === 'user' ? '用户' : 'AI 助手'),
      '', fence + 'text', text, fence, '')
  })
  const blob = new Blob([lines.join('\n')], { type: 'text/markdown;charset=utf-8' })
  const link = document.createElement('a')
  const url = URL.createObjectURL(blob)
  try {
    link.href = url
    link.download = '对话-' + title.replace(/[<>:"/\\|?*\x00-\x1f]/g, '_').slice(0, 80) + '.md'
    document.body.appendChild(link)
    link.click()
  } finally {
    link.remove()
    setTimeout(() => URL.revokeObjectURL(url), 1000)
  }
}

let historyRequest = null
let activeStream = null
let disposed = false

function cancelChatRequests() {
  historyRequest?.abort()
  historyRequest = null
  activeStream?.close()
  activeStream = null
  loadingHistory.value = false
  historyError.value = false
  streaming.value = false
  isLoading.value = false
}

onBeforeUnmount(() => {
  disposed = true
  drafts.value.clear()
  cancelChatRequests()
})

function selectChat(chatId) {
  // 仅在本页内存中按会话暂存，切换时不把草稿带给另一位对话者。
  const previous = currentChatId.value
  if (previous !== chatId) {
    if (previous && inputMessage.value) drafts.value.set(previous, inputMessage.value)
    inputMessage.value = drafts.value.get(chatId) ?? ''
    drafts.value.delete(chatId)
  }
  closeFind()
  cancelChatRequests()
  currentChatId.value = chatId
  messages.value = []
}

// 启动时拉取会话列表；为空则本地生成一个默认会话，等首条消息发送时后端懒创建
onMounted(openSessions)

async function openSessions() {
  if (disposed || sessionBusy.value) return
  sessionBusy.value = true
  sessionError.value = ''
  try {
    if (!await loadSessions() || disposed) return
    if (chatList.value.length > 0) {
      await switchChat(chatList.value[0].id)
    } else {
      startEmptyChat()
    }
  } finally {
    sessionBusy.value = false
  }
}

function startEmptyChat() {
  const id = nextLocalChatId()
  chatList.value.push({ id, name: '对话 ' + extractIndex(id) })
  selectChat(id)
}

let listVersion = 0
async function loadSessions() {
  const version = ++listVersion
  try {
    const res = await fetch('/api/chat/sessions')
    const json = await res.json()
    if (disposed || version !== listVersion) return false
    if (!res.ok || json.code !== 0 || !Array.isArray(json.data)) throw new Error('Invalid sessions')
    chatList.value = json.data.map(s => ({ id: s.chatId, name: s.name }))
    return true
  } catch {
    if (!disposed && version === listVersion) sessionError.value = '读取对话列表失败，请重试。'
    return false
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
  if (disposed || sessionBusy.value || !currentChatId.value) return
  const id = nextLocalChatId()
  const name = '对话 ' + extractIndex(id)
  const previous = currentChatId.value
  sessionBusy.value = true
  sessionError.value = ''
  try {
    const res = await fetch('/api/chat/sessions', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ chatId: id, name })
    })
    if (!res.ok || (await res.json()).code !== 0) throw new Error('Create failed')
    if (disposed) return
    listVersion++
    if (!chatList.value.some(c => c.id === id)) chatList.value.unshift({ id, name })
    if (previous === currentChatId.value) selectChat(id)
  } catch {
    if (!disposed) sessionError.value = '新建失败，原对话和输入内容已保留。'
  } finally {
    sessionBusy.value = false
  }
}

async function switchChat(chatId) {
  if (disposed || (currentChatId.value === chatId && streaming.value)) return
  selectChat(chatId)
  const request = new AbortController()
  historyRequest = request
  loadingHistory.value = true
  try {
    const res = await fetch(`/api/chat/sessions/${encodeURIComponent(chatId)}/messages`, {
      signal: request.signal
    })
    const json = await res.json()
    // 即使 A → B → A，第一次进入 A 的响应也不能覆盖第二次。
    if (historyRequest !== request) return
    if (!res.ok || json.code !== 0 || !Array.isArray(json.data)) throw new Error('Invalid history response')
    messages.value = json.data.map(m => ({ role: m.role, content: m.content }))
    nextTick(scrollToBottom)
  } catch (e) {
    if (historyRequest !== request) return
    historyError.value = true
    console.error('[messages] load failed:', e)
  } finally {
    if (historyRequest === request) {
      loadingHistory.value = false
      historyRequest = null
    }
  }
}

async function deleteChat(chatId) {
  if (disposed || sessionBusy.value || !confirm('确定删除该对话及全部消息和草稿吗？')) return
  sessionBusy.value = true
  sessionError.value = ''
  try {
    const res = await fetch(`/api/chat/sessions/${encodeURIComponent(chatId)}`, { method: 'DELETE' })
    if (!res.ok || (await res.json()).code !== 0) throw new Error('Delete failed')
    if (disposed) return
    listVersion++
    drafts.value.delete(chatId)
    chatList.value = chatList.value.filter(c => c.id !== chatId)
    if (currentChatId.value === chatId) {
      inputMessage.value = ''
      if (chatList.value.length > 0) await switchChat(chatList.value[0].id)
      else startEmptyChat()
    }
  } catch {
    if (!disposed) sessionError.value = '删除失败，对话仍保留，请稍后重试。'
  } finally {
    sessionBusy.value = false
  }
}

function scrollToBottom() {
  if (messagesContainer.value) {
    messagesContainer.value.scrollTop = messagesContainer.value.scrollHeight
  }
}

function sendMessage() {
  if (disposed || !canSend.value) return
  closeFind()
  const text = inputMessage.value.trim()

  // 添加用户消息
  messages.value.push({ role: 'user', content: text })
  inputMessage.value = ''
  isLoading.value = true
  streaming.value = true
  nextTick(scrollToBottom)

  // 创建 AI 回复占位
  // 注意：必须从 messages.value 重新取出 push 后的引用，Vue 3 才会走 reactive proxy；
  // 直接修改原始 plain object 引用会绕过响应式，导致 chunk 能收到但视图不刷新。
  messages.value.push({ role: 'ai', content: '' })
  const aiMessage = messages.value[messages.value.length - 1]

  // SSE 流式请求
  const url = `/api/chat/stream?message=${encodeURIComponent(text)}&chatId=${encodeURIComponent(currentChatId.value)}`
  const eventSource = new EventSource(url)
  activeStream = eventSource

  eventSource.onmessage = (event) => {
    if (activeStream !== eventSource) return
    isLoading.value = false
    aiMessage.content += event.data
    nextTick(scrollToBottom)
  }

  eventSource.onerror = (err) => {
    if (activeStream !== eventSource) return
    // 服务端关闭连接也会触发 onerror，主动关闭以阻止浏览器自动重连。
    eventSource.close()
    activeStream = null
    isLoading.value = false
    streaming.value = false
    if (aiMessage.content) {
      loadSessions()
    } else {
      console.error('[SSE] error:', err)
      aiMessage.content = '抱歉，连接出现问题，请稍后再试。'
    }
  }
}
</script>

<style scoped>
.chat-view {
  display: flex;
  height: calc(100vh - 60px);
  height: calc(100dvh - 60px);
}

/* 侧边栏 */
.sidebar {
  width: clamp(200px, 23vw, 260px);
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

.chat-item:focus-within .delete-btn,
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

.select-chat {
  display: flex;
  align-items: center;
  min-width: 0;
  flex: 1;
  gap: 8px;
  background: transparent;
  text-align: left;
}

.draft-tag {
  flex: none;
  color: #88501a;
  font-size: 12px;
}

.chat-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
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

.conversation-tools {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 24px;
  background: #fff;
  border-bottom: 1px solid #ebedf4;
}

.conversation-tools strong {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 15px;
}

.find-toggle,
.export-btn {
  flex-shrink: 0;
  padding: 7px 12px;
  border-radius: 16px;
  background: #eff1ff;
  color: #4859b7;
  font-size: 13px;
}

.chat-view button:focus-visible {
  outline: 2px solid #5164c2;
  outline-offset: 2px;
}

.find-panel, .session-error {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 8px 20px;
  background: #fff;
  border-bottom: 1px solid #ebedf4;
  font-size: 14px;
}

.find-panel input {
  flex: 1;
  min-width: 0;
  max-width: 460px;
  padding: 8px 12px;
  border: 1px solid #ced4e6;
  border-radius: 8px;
}

.find-count {
  min-width: 46px;
  color: #495074;
  text-align: center;
  font-variant-numeric: tabular-nums;
}

.find-panel button, .session-error button {
  flex: none;
  min-width: 34px;
  min-height: 34px;
  border-radius: 8px;
  background: #eff1ff;
  color: #394b9b;
}

.session-error {
  color: #913910;
}

.found-current :deep(.bubble) {
  outline: 3px solid #d78310;
  outline-offset: 2px;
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
  min-width: 0;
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
@media (max-width: 720px) {
  .chat-view { flex-direction: column; }
  .sidebar {
    width: 100%;
    flex-direction: row;
    border-bottom: 1px solid #e8e8e8;
    border-right: 0;
    align-items: center;
  }
  .sidebar-header { padding: 6px; border-bottom: 0; }
  .sidebar-header h3, .chat-icon { display: none; }
  .chat-list {
    display: flex;
    min-width: 0;
    gap: 4px;
    overflow: auto;
    padding: 6px 6px 6px 0;
  }
  .chat-item {
    flex: none;
    max-width: 165px;
    margin: 0;
    gap: 4px;
    padding: 4px 6px 4px 10px;
  }
  .chat-item .delete-btn { opacity: 1; height: 30px; width: 28px; color: #626671; }
  .select-chat { gap: 4px; min-height: 32px; }
  .chat-main { min-height: 0; }
  .conversation-tools { padding: 8px 10px; gap: 6px; }
  .find-panel { padding: 8px; gap: 4px; }
  .find-toggle, .export-btn { padding: 8px; }
  .messages-container { padding: 14px 12px; }
  .input-area { padding: 10px 12px max(10px, env(safe-area-inset-bottom)); }
  .input-wrapper { gap: 8px; }
  .input-wrapper input { font-size: 16px; }
  .send-btn { padding: 10px 16px; }
}
</style>
