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
  const chat = runInNewContext(script + '\n({switchChat, currentChatId, messages, inputMessage, sendMessage})', {
    ref: value => ({ value }),
    computed: getter => ({ get value() { return getter() } }),
    nextTick: fn => Promise.resolve().then(fn),
    onMounted() {},
    onBeforeUnmount(fn) { unmount = fn },
    AbortController,
    console: { error() {} },
    fetch: (url, options) => new Promise((resolve, reject) => {
      // Ignore abort to simulate a response already queued by the browser.
      requests.push({
        url, reject, signal: options?.signal,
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
  return { chat, requests, streams, unmount }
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
