<template>
  <div class="agent-view">
    <!-- 输入区域 -->
    <div class="input-section card">
      <h2 class="section-title">🤖 超级智能体</h2>
      <p class="section-desc">输入你的目标，智能体将为你分解任务并逐步执行</p>
      <div class="goal-input-area">
        <textarea
          v-model="goal"
          placeholder="例如：帮我制定一个周末约会计划..."
          rows="3"
          :disabled="isRunning"
        ></textarea>
        <button class="run-btn" @click="runAgent" :disabled="isRunning || !goal.trim()">
          {{ isRunning ? '执行中...' : '🚀 执行' }}
        </button>
      </div>
    </div>

    <!-- 推理过程展示区 -->
    <div class="result-section" v-if="steps.length > 0 || isRunning">
      <h3 class="result-title">推理过程</h3>
      <div class="steps-container" ref="stepsContainer">
        <AgentStep v-for="(step, idx) in steps" :key="idx" :step="step" />
        <!-- 执行中加载动画 -->
        <div v-if="isRunning" class="loading-step">
          <div class="typing-indicator">
            <span></span>
            <span></span>
            <span></span>
          </div>
          <span class="loading-text">智能体正在思考...</span>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, nextTick } from 'vue'
import AgentStep from '../components/AgentStep.vue'

const goal = ref('')
const steps = ref([])
const isRunning = ref(false)
const stepsContainer = ref(null)

function scrollToBottom() {
  if (stepsContainer.value) {
    stepsContainer.value.scrollTop = stepsContainer.value.scrollHeight
  }
}

function runAgent() {
  const text = goal.value.trim()
  if (!text || isRunning.value) return

  steps.value = []
  isRunning.value = true

  const url = `/api/agent/run/stream?goal=${encodeURIComponent(text)}`
  const eventSource = new EventSource(url)

  eventSource.onmessage = (event) => {
    try {
      const data = JSON.parse(event.data)
      steps.value.push({
        type: data.type || 'thought',
        content: data.content || ''
      })
      nextTick(scrollToBottom)

      if (data.type === 'finish') {
        isRunning.value = false
        eventSource.close()
      }
    } catch (e) {
      // 如果不是 JSON，当作纯文本显示
      steps.value.push({
        type: 'observation',
        content: event.data
      })
      nextTick(scrollToBottom)
    }
  }

  eventSource.onerror = () => {
    isRunning.value = false
    eventSource.close()
    if (steps.value.length === 0) {
      steps.value.push({
        type: 'observation',
        content: '连接出现问题，请检查后端服务是否正常运行。'
      })
    }
  }
}
</script>

<style scoped>
.agent-view {
  max-width: 900px;
  margin: 0 auto;
  padding: 24px;
}

.input-section {
  padding: 28px;
  margin-bottom: 24px;
}

.section-title {
  font-size: 22px;
  font-weight: 700;
  color: #333;
  margin-bottom: 8px;
}

.section-desc {
  font-size: 14px;
  color: #888;
  margin-bottom: 20px;
}

.goal-input-area {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.goal-input-area textarea {
  width: 100%;
  padding: 14px 18px;
  font-size: 15px;
  border: 2px solid #e8e8e8;
  border-radius: 12px;
  resize: vertical;
  transition: border-color 0.3s;
  background: #f9f9f9;
  line-height: 1.6;
}

.goal-input-area textarea:focus {
  border-color: #667eea;
  background: #fff;
}

.run-btn {
  align-self: flex-end;
  padding: 12px 32px;
  font-size: 15px;
  font-weight: 600;
  color: #fff;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  border-radius: 24px;
  transition: all 0.3s;
}

.run-btn:hover:not(:disabled) {
  transform: translateY(-1px);
  box-shadow: 0 4px 15px rgba(102, 126, 234, 0.4);
}

.result-section {
  margin-top: 8px;
}

.result-title {
  font-size: 16px;
  font-weight: 600;
  color: #555;
  margin-bottom: 16px;
  padding-left: 4px;
}

.steps-container {
  max-height: calc(100vh - 400px);
  overflow-y: auto;
  padding-right: 8px;
}

.loading-step {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 16px;
  background: #f8f9fa;
  border-radius: 12px;
  margin-bottom: 12px;
}

.loading-text {
  font-size: 14px;
  color: #888;
}
</style>
