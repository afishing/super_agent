<template>
  <nav class="navbar">
    <div class="navbar-brand" @click="$router.push('/')">
      <span class="logo">🐟</span>
      <span class="title">Yu AI Agent</span>
    </div>
    <div class="navbar-tabs">
      <router-link to="/" class="tab-item" active-class="active">
        🏠 首页
      </router-link>
      <router-link to="/chat" class="tab-item" active-class="active">
        💕 恋爱大师
      </router-link>
      <router-link to="/agent" class="tab-item" active-class="active">
        🤖 超级智能体
      </router-link>
      <router-link to="/vision" class="tab-item" active-class="active">
        👁️ 图像识别
      </router-link>
    </div>
  </nav>
</template>

<script setup>
</script>

<style scoped>
.navbar {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  height: 60px;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 24px;
  z-index: 1000;
  box-shadow: 0 2px 12px rgba(102, 126, 234, 0.4);
}

.navbar-brand {
  display: flex;
  align-items: center;
  gap: 8px;
}

.logo {
  font-size: 24px;
}

.title {
  font-size: 18px;
  font-weight: 600;
  color: #fff;
  letter-spacing: 1px;
}

.navbar-tabs {
  display: flex;
  gap: 4px;
}

.tab-item {
  padding: 8px 20px;
  color: rgba(255, 255, 255, 0.75);
  text-decoration: none;
  font-size: 14px;
  font-weight: 500;
  border-radius: 20px;
  transition: all 0.3s ease;
}

.tab-item:hover {
  color: #fff;
  background: rgba(255, 255, 255, 0.15);
}

.tab-item.active {
  color: #667eea;
  background: #fff;
  font-weight: 600;
}
@media (max-width: 760px) {
  .navbar { padding: 0 10px; gap: 8px; }
  .navbar-brand .title { display: none; }
  .navbar-tabs { min-width: 0; overflow-x: auto; }
  .tab-item { padding: 8px 10px; white-space: nowrap; }
}
</style>
