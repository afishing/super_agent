<template>
  <div class="vision-view">
    <div class="upload-section card">
      <h2 class="section-title">👁️ 图像识别智能体</h2>
      <p class="section-desc">上传一张图片，AI 将为你识别并描述图片内容</p>

      <!-- 上传区域 -->
      <div
        class="drop-zone"
        :class="{ 'drop-zone-active': isDragging }"
        @dragover.prevent="isDragging = true"
        @dragleave.prevent="isDragging = false"
        @drop.prevent="handleDrop"
        @click="triggerFileInput"
      >
        <div v-if="!previewUrl" class="drop-zone-content">
          <span class="drop-icon">📷</span>
          <p class="drop-text">点击或拖拽上传图片</p>
          <p class="drop-hint">支持 JPG / PNG / GIF / WebP</p>
        </div>
        <div v-else class="preview-wrapper">
          <img :src="previewUrl" class="preview-image" alt="预览" />
          <button class="remove-btn" @click.stop="clearImage">✕</button>
        </div>
      </div>
      <input ref="fileInput" type="file" accept="image/*" style="display: none" @change="handleFileSelect" />

      <!-- 问题输入 -->
      <div class="question-area">
        <textarea
          v-model="question"
          placeholder="你想了解图片的什么？（默认：请描述这张图片的内容）"
          rows="2"
          :disabled="isAnalyzing"
        ></textarea>
        <button class="analyze-btn" @click="analyzeImage" :disabled="isAnalyzing || !selectedFile">
          {{ isAnalyzing ? '识别中...' : '🔍 开始识别' }}
        </button>
      </div>
    </div>

    <!-- 结果区域 -->
    <div class="result-section" v-if="result || isAnalyzing">
      <div class="result-card card">
        <h3 class="result-title">识别结果</h3>
        <div class="result-content" v-if="result">{{ result }}</div>
        <div v-if="isAnalyzing" class="loading-area">
          <div class="typing-indicator">
            <span></span><span></span><span></span>
          </div>
          <span class="loading-text">AI 正在识别图片...</span>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'

const fileInput = ref(null)
const selectedFile = ref(null)
const previewUrl = ref('')
const question = ref('')
const result = ref('')
const isAnalyzing = ref(false)
const isDragging = ref(false)

function triggerFileInput() {
  fileInput.value.click()
}

function handleFileSelect(e) {
  const file = e.target.files[0]
  if (file) setImage(file)
}

function handleDrop(e) {
  isDragging.value = false
  const file = e.dataTransfer.files[0]
  if (file && file.type.startsWith('image/')) setImage(file)
}

function setImage(file) {
  selectedFile.value = file
  previewUrl.value = URL.createObjectURL(file)
  result.value = ''
}

function clearImage() {
  selectedFile.value = null
  previewUrl.value = ''
  result.value = ''
  if (fileInput.value) fileInput.value.value = ''
}

function analyzeImage() {
  if (!selectedFile.value || isAnalyzing.value) return

  isAnalyzing.value = true
  result.value = ''

  const formData = new FormData()
  formData.append('file', selectedFile.value)
  if (question.value.trim()) {
    formData.append('question', question.value.trim())
  }

  // 使用 fetch + EventSource 不支持 POST，所以用 fetch 读取 SSE 流
  fetch('/api/vision/analyze/stream', {
    method: 'POST',
    body: formData
  })
    .then(response => {
      if (!response.ok) throw new Error('请求失败: ' + response.status)
      const reader = response.body.getReader()
      const decoder = new TextDecoder()

      function read() {
        reader.read().then(({ done, value }) => {
          if (done) {
            isAnalyzing.value = false
            return
          }
          const text = decoder.decode(value, { stream: true })
          // 解析 SSE data: 行
          const lines = text.split('\n')
          for (const line of lines) {
            if (line.startsWith('data:')) {
              const data = line.slice(5)
              if (data.trim()) {
                result.value += data
              }
            }
          }
          read()
        }).catch(() => {
          isAnalyzing.value = false
        })
      }
      read()
    })
    .catch(err => {
      isAnalyzing.value = false
      result.value = '识别失败: ' + err.message
    })
}
</script>

<style scoped>
.vision-view {
  max-width: 800px;
  margin: 0 auto;
  padding: 24px;
}

.upload-section {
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

/* 拖拽上传区域 */
.drop-zone {
  border: 2px dashed #d0d5dd;
  border-radius: 12px;
  padding: 40px 20px;
  text-align: center;
  cursor: pointer;
  transition: all 0.3s;
  margin-bottom: 20px;
  min-height: 200px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #fafbfc;
}

.drop-zone:hover,
.drop-zone-active {
  border-color: #667eea;
  background: #f0f2ff;
}

.drop-zone-content {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
}

.drop-icon {
  font-size: 48px;
}

.drop-text {
  font-size: 16px;
  color: #555;
  font-weight: 500;
}

.drop-hint {
  font-size: 12px;
  color: #aaa;
}

/* 图片预览 */
.preview-wrapper {
  position: relative;
  display: inline-block;
}

.preview-image {
  max-width: 100%;
  max-height: 300px;
  border-radius: 8px;
  object-fit: contain;
}

.remove-btn {
  position: absolute;
  top: -8px;
  right: -8px;
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: #ff4d4f;
  color: #fff;
  font-size: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  border: 2px solid #fff;
  box-shadow: 0 2px 6px rgba(0,0,0,0.15);
}

/* 问题输入 */
.question-area {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.question-area textarea {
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

.question-area textarea:focus {
  border-color: #667eea;
  background: #fff;
}

.analyze-btn {
  align-self: flex-end;
  padding: 12px 32px;
  font-size: 15px;
  font-weight: 600;
  color: #fff;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  border-radius: 24px;
  transition: all 0.3s;
}

.analyze-btn:hover:not(:disabled) {
  transform: translateY(-1px);
  box-shadow: 0 4px 15px rgba(102, 126, 234, 0.4);
}

/* 结果区域 */
.result-section {
  margin-top: 8px;
}

.result-card {
  padding: 24px;
}

.result-title {
  font-size: 16px;
  font-weight: 600;
  color: #555;
  margin-bottom: 16px;
}

.result-content {
  font-size: 15px;
  line-height: 1.8;
  color: #333;
  white-space: pre-wrap;
}

.loading-area {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 16px;
  background: #f8f9fa;
  border-radius: 12px;
}

.loading-text {
  font-size: 14px;
  color: #888;
}
</style>
