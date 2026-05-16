<template>
  <div class="step-item fade-in" :class="step.type">
    <div class="step-icon">
      <span v-if="step.type === 'thought'">💭</span>
      <span v-else-if="step.type === 'action'">⚡</span>
      <span v-else-if="step.type === 'observation'">📋</span>
      <span v-else-if="step.type === 'plan'">📝</span>
      <span v-else-if="step.type === 'finish'">✅</span>
      <span v-else>📌</span>
    </div>
    <div class="step-content">
      <div class="step-label">
        <span v-if="step.type === 'thought'">思考</span>
        <span v-else-if="step.type === 'action'">执行操作</span>
        <span v-else-if="step.type === 'observation'">观察结果</span>
        <span v-else-if="step.type === 'plan'">计划</span>
        <span v-else-if="step.type === 'finish'">最终结果</span>
        <span v-else>步骤</span>
      </div>
      <div class="step-text" v-if="step.type === 'plan'">
        <ol>
          <li v-for="(item, idx) in planItems" :key="idx">{{ item }}</li>
        </ol>
      </div>
      <div class="step-text" v-else>{{ step.content }}</div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  step: {
    type: Object,
    required: true
  }
})

const planItems = computed(() => {
  if (props.step.type !== 'plan') return []
  return props.step.content.split('\n').filter(item => item.trim())
})
</script>

<style scoped>
.step-item {
  display: flex;
  gap: 12px;
  padding: 16px;
  margin-bottom: 12px;
  border-radius: 12px;
  align-items: flex-start;
}

.step-item.thought {
  background: #f8f9fa;
  border-left: 3px solid #999;
}

.step-item.action {
  background: #eef2ff;
  border-left: 3px solid #667eea;
}

.step-item.observation {
  background: #f0fdf4;
  border-left: 3px solid #22c55e;
}

.step-item.plan {
  background: #fffbeb;
  border-left: 3px solid #f59e0b;
}

.step-item.finish {
  background: linear-gradient(135deg, #667eea10 0%, #764ba210 100%);
  border: 2px solid #667eea;
}

.step-icon {
  font-size: 20px;
  flex-shrink: 0;
  width: 32px;
  height: 32px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.step-content {
  flex: 1;
  min-width: 0;
}

.step-label {
  font-size: 12px;
  font-weight: 600;
  text-transform: uppercase;
  margin-bottom: 6px;
  color: #666;
}

.step-text {
  font-size: 14px;
  line-height: 1.7;
  color: #333;
  white-space: pre-wrap;
  word-break: break-word;
}

.step-text ol {
  padding-left: 20px;
}

.step-text ol li {
  margin-bottom: 4px;
}
</style>
