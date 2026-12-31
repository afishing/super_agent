// Run from yu-ai-agent-web with node --test test/chat-view.test.mjs
import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { runInNewContext } from 'node:vm'

const view = readFileSync(new URL('../src/views/ChatView.vue', import.meta.url), 'utf8')
const script = view.match(/<script setup>([\s\S]+?)<\/script>/)[1].replace(/^import .*$/gm, '')

function setup() {
  const requests = []
  const streams = []
  let unmount
  const downloads = []
  const blobs = new Map()
  const chat = runInNewContext(script + '\n({switchChat, currentChatId, messages, inputMessage, sendMessage, chatList, exportMarkdown, deleteChat, createNewChat, openSessions, sessionError, finding, query, matches, resultPosition, moveMatch, closeFind})', {
    ref: value => ({ value }),
    computed: getter => ({ get value() { return getter() } }),
    nextTick: fn => Promise.resolve().then(fn),
    onMounted() {},
    onBeforeUnmount(fn) { unmount = fn },
    AbortController, Blob, confirm: () => true,
    URL: {
      createObjectURL(blob) { blobs.set('blob:test', blob); return 'blob:test' },
      revokeObjectURL(url) { blobs.delete(url) }
    },
    document: {
      body: { appendChild() {} },
      createElement: () => ({
        click() { downloads.push({ filename: this.download, blob: blobs.get(this.href) }) },
        remove() {}
      })
    },
    setTimeout: fn => fn(),
    console: { error() {} },
    fetch: (url, options) => new Promise((resolve, reject) => {
      // Ignore abort to simulate a response already queued by the browser.
      requests.push({
        url, reject, signal: options?.signal, respond: (data, code = 0) => resolve({ ok: true, json: async () => ({ code, data }) }),
        finish: content => resolve({ ok: true, json: async () => ({
          code: 0, data: [{ role: 'user', content }]
        }) })
      })
    }),
    EventSource: class {
      constructor() { streams.push(this) }
      close() { this.closed = true }
    }
  })
  return { chat, requests, streams, unmount, downloads, blobs }
}

test('out-of-order history cannot overwrite a newer visit to the same chat', async () => {
  const { chat, requests } = setup()
  const a = chat.switchChat('a')
  const b = chat.switchChat('b')
  const secondA = chat.switchChat('a')
  requests[2].finish('latest')
  await secondA
  requests[0].finish('old')
  requests[1].reject(new Error('late error'))
  await Promise.all([a, b])
  assert.equal(chat.currentChatId.value, 'a')
  assert.equal(chat.messages.value[0].content, 'latest')
  assert.ok(requests[0].signal.aborted && requests[1].signal.aborted)
})

test('old history disappears immediately and pending history blocks sending', async () => {
  const { chat, requests, streams } = setup()
  chat.messages.value = [{ content: 'previous conversation' }]
  const pending = chat.switchChat('next')
  assert.equal(chat.messages.value.length, 0)
  chat.inputMessage.value = 'draft'
  await chat.sendMessage()
  assert.equal(streams.length, 0)
  assert.equal(chat.inputMessage.value, 'draft')
  requests[0].finish('saved')
  await pending
  await chat.sendMessage()
  assert.equal(streams.length, 1)
})

test('switching and unmounting close active resources and ignore late callbacks', async () => {
  const { chat, requests, streams, unmount } = setup()
  chat.currentChatId.value = 'a'
  chat.inputMessage.value = 'hello'
  await chat.sendMessage()
  const stream = streams[0]
  const late = stream.onmessage
  const pending = chat.switchChat('b')
  assert.ok(stream.closed)
  late({ data: 'old reply' })
  unmount()
  assert.ok(requests[0].signal.aborted)
  requests[0].finish('arrived after unmount')
  await pending
  assert.equal(chat.messages.value.length, 0)
})

test('history failure blocks sending until a retry succeeds', async () => {
  const { chat, requests, streams } = setup()
  const failed = chat.switchChat('a')
  requests[0].reject(new Error('offline'))
  await failed
  chat.inputMessage.value = 'draft'
  chat.sendMessage()
  assert.equal(streams.length, 0)
  const retry = chat.switchChat('a')
  requests[1].finish('saved')
  await retry
  chat.sendMessage()
  assert.equal(streams.length, 1)
})

test('receiving the first chunk does not allow overlapping replies', () => {
  const { chat, streams, unmount } = setup()
  chat.currentChatId.value = 'a'
  chat.inputMessage.value = 'hello'
  chat.sendMessage()
  streams[0].onmessage({ data: 'first' })
  chat.inputMessage.value = 'next'
  chat.sendMessage()
  assert.equal(streams.length, 1)
  streams[0].onmessage({ data: ' second' })
  assert.equal(chat.messages.value[1].content, 'first second')
  streams[0].onerror()
  assert.ok(streams[0].closed)
  chat.sendMessage()
  assert.equal(streams.length, 2)
  unmount()
  assert.ok(streams[1].closed)
})

test('local Markdown download preserves roles and raw text, excluding drafts', async () => {
  const { chat, requests, downloads, blobs } = setup()
  chat.currentChatId.value = 'a'
  chat.chatList.value = [{ id: 'a', name: '计划/讨论' }, { id: 'b', name: '其他对话' }]
  chat.messages.value = [
    { role: 'user', content: '第一行\n第二行' },
    { role: 'ai', content: '~~~\n<img src="example">\n~~~' }
  ]
  chat.inputMessage.value = '保密草稿'
  chat.exportMarkdown()
  assert.equal(downloads[0].filename, '对话-计划_讨论.md')
  const text = await downloads[0].blob.text()
  assert.ok(text.includes('# 计划/讨论\n\n## 1. 用户'))
  assert.ok(text.includes('第一行\n第二行'))
  assert.ok(text.includes('## 2. AI 助手\n\n~~~~text\n~~~\n<img src="example">\n~~~\n~~~~'))
  assert.ok(!text.includes('保密草稿') && !text.includes('其他对话'))
  assert.equal(requests.length, 0)
  assert.equal(blobs.size, 0)
})

test('empty, pending and partially streamed conversations cannot be exported', async () => {
  const { chat, requests, streams, downloads } = setup()
  chat.exportMarkdown()
  const pending = chat.switchChat('a')
  chat.exportMarkdown()
  requests[0].finish('hello')
  await pending
  chat.inputMessage.value = 'question'
  chat.sendMessage()
  streams[0].onmessage({ data: 'unfinished' })
  chat.exportMarkdown()
  assert.equal(downloads.length, 0)
  streams[0].onerror()
  chat.exportMarkdown()
  assert.equal(downloads.length, 1)
})

test('Markdown headings preserve punctuation and neutralize image syntax', async () => {
  const { chat, downloads } = setup()
  chat.currentChatId.value = 'a'
  chat.chatList.value = [{ id: 'a', name: '![清单](x) *对比* A_B\n#1' }]
  chat.messages.value = [{ role: 'user', content: 'hello' }]
  chat.exportMarkdown()
  assert.equal((await downloads[0].blob.text()).split('\n')[0],
    '# \\!\\[清单\\](x) \\*对比\\* A\\_B \\#1')
})

test('drafts stay in their own chat, survive a retry and clear on send', async () => {
  const { chat, requests, streams } = setup()
  const visit = async id => {
    const pending = chat.switchChat(id)
    requests.at(-1).finish(id)
    await pending
  }
  await visit('a')
  chat.inputMessage.value = ' draft A '
  await visit('b')
  assert.equal(chat.inputMessage.value, '')
  chat.inputMessage.value = 'draft B'
  await visit('a')
  assert.equal(chat.inputMessage.value, ' draft A ')
  await visit('a')
  assert.equal(chat.inputMessage.value, ' draft A ')
  chat.sendMessage()
  assert.equal(streams.length, 1)
  await visit('b')
  assert.equal(chat.inputMessage.value, 'draft B')
  await visit('a')
  assert.equal(chat.inputMessage.value, '')
})

test('failed deletion keeps the chat and its draft; a reused id starts clean', async () => {
  const { chat, requests } = setup()
  chat.currentChatId.value = 'chat_1'
  chat.chatList.value = [{ id: 'chat_1', name: 'old' }]
  chat.inputMessage.value = 'do not copy'
  const first = chat.deleteChat('chat_1')
  requests.at(-1).respond(null, 500)
  await first
  assert.equal(chat.chatList.value[0].name, 'old')
  assert.equal(chat.inputMessage.value, 'do not copy')
  const second = chat.deleteChat('chat_1')
  requests.at(-1).respond('deleted')
  await second
  assert.equal(chat.currentChatId.value, 'chat_1')
  assert.equal(chat.inputMessage.value, '')
})

test('a failed creation cannot discard the active draft', async () => {
  const { chat, requests } = setup()
  chat.currentChatId.value = 'chat_1'
  chat.chatList.value = [{ id: 'chat_1', name: 'old' }]
  chat.inputMessage.value = 'draft'
  const one = chat.createNewChat()
  const two = chat.createNewChat()
  for (const request of requests) request.respond(null, 500)
  await Promise.all([one, two])
  assert.equal(requests.length, 1)
  assert.equal(chat.chatList.value.length, 1)
  assert.equal(chat.inputMessage.value, 'draft')
})

test('local find counts matching messages and wraps without network calls', () => {
  const { chat, requests } = setup()
  chat.messages.value = [
    { content: '[A] [A]' }, { content: 'other' }, { content: 'prefix [a]' }
  ]
  chat.query.value = ' [a] '
  assert.deepEqual(Array.from(chat.matches.value), [0, 2])
  chat.moveMatch(-1)
  assert.equal(chat.resultPosition.value, 1)
  chat.moveMatch(1)
  assert.equal(chat.resultPosition.value, 0)
  chat.closeFind()
  assert.equal(chat.matches.value.length, 0)
  assert.equal(requests.length, 0)
})

test('an unavailable session list cannot masquerade as an empty account', async () => {
  const { chat, requests } = setup()
  const pending = chat.openSessions()
  requests[0].reject(new Error('offline'))
  await pending
  assert.ok(chat.sessionError.value)
  assert.equal(chat.currentChatId.value, '')
  assert.equal(chat.chatList.value.length, 0)
  const retry = chat.openSessions()
  requests[1].respond([])
  await retry
  assert.equal(chat.sessionError.value, '')
  assert.equal(chat.currentChatId.value, 'chat_1')
})
