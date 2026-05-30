<template>
  <div class="home-view">
    <div class="hero-section">
      <h1 class="hero-title">🐟 Yu AI Agent</h1>
      <p class="hero-subtitle">选择一个智能体，开始你的 AI 之旅</p>
    </div>

    <div class="agent-cards">
      <!-- 恋爱大师卡片 -->
      <div class="agent-card love-card" @click="$router.push('/chat')">
        <div class="card-icon">💕</div>
        <h2 class="card-title">AI 恋爱大师</h2>
        <p class="card-desc">
          「鱼哥」—— 一位阅人无数、温柔又犀利的恋爱导师。
          会共情、会剖析、会给落地话术，不像那些只会说"加强沟通"的套话怪。
        </p>
        <div class="card-features">
          <span class="feature-tag">💬 流式对话</span>
          <span class="feature-tag">🧠 对话记忆</span>
          <span class="feature-tag">📚 RAG 知识库</span>
          <span class="feature-tag">🗂️ 多会话管理</span>
        </div>
        <div class="card-footer">
          <span class="enter-hint">进入对话 →</span>
        </div>
      </div>

      <!-- 超级智能体卡片 -->
      <div class="agent-card react-card" @click="$router.push('/agent')">
        <div class="card-icon">🤖</div>
        <h2 class="card-title">超级智能体</h2>
        <p class="card-desc">
          基于 ReAct（推理 + 行动）循环的自主智能体。给它一个目标，它会自己规划步骤、
          调用工具、逐步执行，直到任务完成。
        </p>
        <div class="card-features">
          <span class="feature-tag">🔍 网页搜索</span>
          <span class="feature-tag">🌐 网页抓取</span>
          <span class="feature-tag">⬇️ 资源下载</span>
        </div>
        <div class="card-footer">
          <span class="enter-hint">开始任务 →</span>
        </div>
      </div>

      <!-- 图像识别卡片 -->
      <div class="agent-card vision-card" @click="$router.push('/vision')">
        <div class="card-icon">👁️</div>
        <h2 class="card-title">图像识别智能体</h2>
        <p class="card-desc">
          上传一张图片，AI 将为你识别并详细描述图片内容。支持物体识别、文字转录、场景理解等。
          基于 glm-4v 多模态模型。
        </p>
        <div class="card-features">
          <span class="feature-tag">📷 图片上传</span>
          <span class="feature-tag">🔍 物体识别</span>
          <span class="feature-tag">📝 文字转录</span>
          <span class="feature-tag">💡 场景理解</span>
        </div>
        <div class="card-footer">
          <span class="enter-hint">上传图片 →</span>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
</script>

<style scoped>
.home-view {
  max-width: 960px;
  margin: 0 auto;
  padding: 24px;
}

.hero-section {
  text-align: center;
  padding: 48px 0 36px;
}

.hero-title {
  font-size: 36px;
  font-weight: 800;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  -webkit-background-clip: text;
  -webkit-text-fill-color: transparent;
  background-clip: text;
  margin-bottom: 12px;
}

.hero-subtitle {
  font-size: 16px;
  color: #888;
}

.agent-cards {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 24px;
}

@media (max-width: 900px) {
  .agent-cards {
    grid-template-columns: repeat(2, 1fr);
  }
}

@media (max-width: 600px) {
  .agent-cards {
    grid-template-columns: 1fr;
  }
}

.agent-card {
  background: #fff;
  border-radius: 16px;
  padding: 32px 28px;
  cursor: pointer;
  transition: all 0.3s ease;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.06);
  border: 2px solid transparent;
  display: flex;
  flex-direction: column;
}

.agent-card:hover {
  transform: translateY(-4px);
  box-shadow: 0 8px 30px rgba(0, 0, 0, 0.12);
}

.love-card:hover {
  border-color: #ff6b9d;
}

.react-card:hover {
  border-color: #667eea;
}

.vision-card:hover {
  border-color: #10b981;
}

.card-icon {
  font-size: 48px;
  margin-bottom: 16px;
}

.card-title {
  font-size: 22px;
  font-weight: 700;
  color: #333;
  margin-bottom: 12px;
}

.card-desc {
  font-size: 14px;
  color: #666;
  line-height: 1.7;
  margin-bottom: 20px;
  flex: 1;
}

.card-features {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 20px;
}

.feature-tag {
  font-size: 12px;
  padding: 4px 10px;
  border-radius: 12px;
  background: #f0f2f5;
  color: #555;
  white-space: nowrap;
}

.love-card .feature-tag {
  background: #fff0f5;
  color: #d63384;
}

.react-card .feature-tag {
  background: #eef0ff;
  color: #5b5fc7;
}

.vision-card .feature-tag {
  background: #ecfdf5;
  color: #059669;
}

.card-footer {
  padding-top: 16px;
  border-top: 1px solid #f0f0f0;
}

.enter-hint {
  font-size: 14px;
  font-weight: 600;
  color: #999;
  transition: color 0.3s;
}

.love-card:hover .enter-hint {
  color: #ff6b9d;
}

.react-card:hover .enter-hint {
  color: #667eea;
}

.vision-card:hover .enter-hint {
  color: #10b981;
}
</style>
