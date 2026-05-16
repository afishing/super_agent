<template>
  <div class="message-wrapper fade-in" :class="{ 'user-message': msg.role === 'user', 'ai-message': msg.role === 'ai' }">
    <div class="avatar">
      {{ msg.role === 'user' ? '🧑' : '💕' }}
    </div>
    <div class="bubble">
      <p class="content">{{ msg.content }}</p>
    </div>
  </div>
</template>

<script setup>
defineProps({
  msg: {
    type: Object,
    required: true
  }
})
</script>

<style scoped>
.message-wrapper {
  display: flex;
  gap: 12px;
  margin-bottom: 16px;
  align-items: flex-start;
}

.user-message {
  flex-direction: row-reverse;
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
  max-width: 70%;
  padding: 12px 16px;
  border-radius: 16px;
  word-break: break-word;
  white-space: pre-wrap;
}

.user-message .bubble {
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  color: #fff;
  border-top-right-radius: 4px;
}

.ai-message .bubble {
  background: #fff;
  color: #333;
  border-top-left-radius: 4px;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.06);
}

.content {
  font-size: 14px;
  line-height: 1.6;
}
</style>
