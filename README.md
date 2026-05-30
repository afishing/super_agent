<div align="center">

# 🐟 Yu AI Agent · 多模态 AI 智能体平台

> 基于 **Spring AI 1.0.0** + **Vue 3** 打造的多模块 AI 应用集 —— 恋爱大师 · 超级智能体 · 图像识别

[![Java](https://img.shields.io/badge/Java-17-orange?logo=openjdk&logoColor=white)](https://www.oracle.com/java/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.6-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Spring AI](https://img.shields.io/badge/Spring%20AI-1.0.0-6DB33F?logo=spring&logoColor=white)](https://spring.io/projects/spring-ai)
[![Vue](https://img.shields.io/badge/Vue-3.x-4FC08D?logo=vue.js&logoColor=white)](https://vuejs.org/)
[![Vite](https://img.shields.io/badge/Vite-5.x-646CFF?logo=vite&logoColor=white)](https://vitejs.dev/)
[![GLM](https://img.shields.io/badge/LLM-glm--4v--flash-FF6F00?logo=openai&logoColor=white)](https://open.bigmodel.cn)
[![Maven](https://img.shields.io/badge/Maven-3.x-C71A36?logo=apachemaven&logoColor=white)](https://maven.apache.org/)
[![License](https://img.shields.io/badge/License-MIT-blue.svg)](https://opensource.org/licenses/MIT)

</div>

---

## 📖 项目简介

**Yu AI Agent** 是一个集「恋爱大师」+「超级智能体」+「图像识别」三位于一体的多模块 AI 平台：
- 💕 **AI 恋爱大师「鱼哥」** —— 会共情、会剖析、会给落地话术、会反问的对话型 AI
- 🤖 **超级智能体（ReAct）** —— 自主规划、调用工具、完成任务的 Agent
- 👁️ **图像识别智能体** —— 上传图片，AI 为你识别内容、转录文字、理解场景
- 🖼️ **MCP 服务** —— Pexels 图片搜索的 Model Context Protocol 服务

---

## 📸 效果展示

<table>
  <tr>
    <td align="center"><b>🏠 平台首页</b></td>
    <td align="center"><b>💕 AI 恋爱大师</b></td>
  </tr>
  <tr>
    <td><img src="screenshot/img_2.png" alt="平台首页" width="400"/></td>
    <td><img src="screenshot/img_1.png" alt="AI恋爱大师" width="400"/></td>
  </tr>
  <tr>
    <td align="center"><b>🤖 超级智能体</b></td>
    <td align="center"><b>👁️ 图像识别</b></td>
  </tr>
  <tr>
    <td><img src="screenshot/img.png" alt="超级智能体" width="400"/></td>
    <td><img src="screenshot/img_3.png" alt="图像识别" width="400"/></td>
  </tr>
</table>

---

## ✨ 核心特性

| 特性 | 说明 |
|------|------|
| 💬 **流式对话** | 基于 SSE 的逐字回显，Spring Boot 3.x 默认 UTF-8 写出 |
| 🧠 **对话记忆** | 基于本地文件持久化（`chat-memory/{chatId}.json`） |
| 📚 **会话管理** | 多会话、自动持久化、刷新不丢、可删除 |
| 🌹 **强人设 Prompt** | "鱼哥"四段式：共情 → 剖析 → 策略 → 反问 |
| 🔍 **RAG 检索** | 基于 PgVector 的本地知识库问答（可开关） |
| 🛠️ **工具调用** | Web 搜索、网页抓取、资源下载 |
| 👁️ **图像识别** | 基于 glm-4v-flash 多模态模型，支持物体识别、文字转录 |
| 📊 **结构化输出** | LoveReport 实体反序列化 |
| 📑 **OpenAPI** | Knife4j 自动文档 |

---

## 🧱 模块架构

```mermaid
graph TB
    subgraph Frontend["🖥️ yu-ai-agent-web (Vue 3 + Vite)"]
        HomeView[HomeView 三卡片首页]
        ChatView[ChatView 对话界面]
        AgentView[AgentView 智能体界面]
        VisionView[VisionView 图像识别界面]
    end

    subgraph App["💕 yu-ai-agent-app (恋爱大师 :8123)"]
        ChatController[ChatController]
        AiConfig[AiConfig + ChatClient]
        ChatMemory[FileBasedChatMemory]
        SessionRepo[ChatSessionRepository]
        RAG[RagController + PgVector]
    end

    subgraph Agent["🤖 yu-ai-agent-agent (智能体 + 图像识别 :8125)"]
        AgentCtrl[AgentController]
        VisionCtrl[VisionController]
        ReActAgent[ReActAgent 推理-行动循环]
    end

    subgraph Tools["🛠️ yu-ai-agent-tools (工具集)"]
        T1[WebSearchTool]
        T2[WebScrapeTool]
        T3[ResourceDownloadTool]
    end

    subgraph MCP["🖼️ yu-ai-agent-mcp (Model Context Protocol)"]
        Pexels[Pexels 图片搜索]
    end

    subgraph Common["📦 yu-ai-agent-common"]
        Resp[BaseResponse / ResultUtils]
    end

    ChatView -->|SSE /api/chat/stream| ChatController
    AgentView -->|SSE /api/agent/run/stream| AgentCtrl
    VisionView -->|POST /api/vision/analyze/stream| VisionCtrl
    ChatController --> AiConfig
    AiConfig --> ChatMemory
    ChatController --> SessionRepo
    AgentCtrl --> ReActAgent
    ReActAgent --> Tools
    App --> Common
    Agent --> Common
    Agent --> Tools
```

---

## 🛠️ 技术栈

### 后端

| 类别 | 技术 |
|------|------|
| ☕ 语言 | Java 17 |
| 🌱 框架 | Spring Boot 3.3.6 |
| 🤖 AI | Spring AI 1.0.0 (OpenAI 适配智谱 GLM) |
| 🧠 模型 | `glm-4v-flash`（对话+图像识别）/ `embedding-3`（向量） |
| 🗄️ 向量库 | PostgreSQL + PgVector |
| 📄 文档 | Knife4j (OpenAPI 3) |
| 🔧 构建 | Maven (多模块) |
| 🧰 工具 | jsoup（爬虫）、iText7（PDF）、Kryo |

### 前端

| 类别 | 技术 |
|------|------|
| 🎨 框架 | Vue 3 (Composition API + `<script setup>`) |
| ⚡ 构建 | Vite 5 |
| 🛣️ 路由 | vue-router 4 |
| 🌐 通信 | 原生 `EventSource` (SSE) + `fetch` |

---

## 📂 目录结构

```
super_agent/
├── 💕 yu-ai-agent-app/         # 恋爱大师主应用（端口 8123）
│   ├── advisor/                # 日志 Advisor
│   ├── chatmemory/             # 文件对话记忆
│   ├── config/                 # AI / CORS / Knife4j 配置
│   ├── controller/             # ChatController / RagController
│   ├── model/                  # ChatRequest / ChatSession / LoveReport
│   ├── rag/                    # RAG 配置
│   └── repository/             # ChatSessionRepository（文件实现）
│
├── 🤖 yu-ai-agent-agent/       # 智能体 + 图像识别（端口 8125）
│   ├── core/                   # ReActAgent
│   ├── controller/             # AgentController / VisionController
│   └── model/                  # AgentState / PlanStep / ThoughtRecord
│
├── 🛠️ yu-ai-agent-tools/       # 工具集
│   ├── WebSearchTool
│   ├── WebScrapeTool
│   └── ResourceDownloadTool
│
├── 🖼️ yu-ai-agent-mcp/         # MCP 服务（Pexels 图片搜索）
├── 📦 yu-ai-agent-common/      # 通用模块（BaseResponse / ResultUtils）
│
├── 🖥️ yu-ai-agent-web/         # Vue 3 前端
│   ├── src/
│   │   ├── views/              # HomeView / ChatView / AgentView / VisionView
│   │   ├── components/         # ChatMessage / AgentStep / NavBar
│   │   └── router/
│   └── vite.config.js          # 已配置 /api/chat、/api/rag、/api/agent、/api/vision 代理
│
├── 📸 screenshot/              # 效果截图
├── 💾 chat-memory/             # 对话历史 & 会话索引（文件持久化）
└── 📜 pom.xml                  # Maven 父 POM
```

---

## 🚀 快速开始

### ✅ 前置条件

- ☕ JDK **17+**
- 🌱 Maven **3.6+**
- 📦 Node.js **18+** & npm
- 🐘 PostgreSQL（仅 RAG 启用时需要，可选）
- 🔑 智谱 GLM API Key → https://open.bigmodel.cn

### 1️⃣ 配置 API Key

编辑 [`yu-ai-agent-app/src/main/resources/application.yml`](yu-ai-agent-app/src/main/resources/application.yml)：

```yaml
spring:
  ai:
    openai:
      api-key: <your-zhipu-glm-api-key>
      base-url: https://open.bigmodel.cn
      chat:
        completions-path: /api/paas/v4/chat/completions
        options:
          model: glm-4-flash
```

### 2️⃣ 启动后端

```bash
# 在项目根目录
mvn -pl yu-ai-agent-app -am spring-boot:run
```

### 3️⃣ 启动前端

```bash
cd yu-ai-agent-web
npm install
npm run dev
```

打开 👉 http://localhost:5173

---

### 4️⃣ 启动智能体模块（可选）

```bash
mvn -pl yu-ai-agent-agent -am spring-boot:run
```

> 🤖 超级智能体 + 👁️ 图像识别 在端口 8125 上运行

---

## 🧪 接口一览

### 💕 恋爱大师（端口 8123）

| 方法 | 路径 | 说明 |
|------|------|------|
| 📩 POST | `/api/chat` | 同步对话 |
| 📡 GET | `/api/chat/stream` | SSE 流式对话 |
| 📊 POST | `/api/chat/report` | 生成结构化恋爱报告 |
| 📋 GET | `/api/chat/sessions` | 会话列表（按更新时间倒序） |
| ➕ POST | `/api/chat/sessions` | 创建会话 |
| 📜 GET | `/api/chat/sessions/{chatId}/messages` | 拉取历史消息 |
| 🗑️ DELETE | `/api/chat/sessions/{chatId}` | 删除会话与消息 |
| 🧹 DELETE | `/api/chat/memory/{chatId}` | 仅清空消息记忆 |

> 📘 Knife4j 文档：`http://localhost:8123/doc.html`

### 🤖 超级智能体 & 👁️ 图像识别（端口 8125）

| 方法 | 路径 | 说明 |
|------|------|------|
| 📡 GET | `/api/agent/run/stream` | SSE 流式执行 ReAct 任务 |
| 🖼️ POST | `/api/vision/analyze` | 同步图片识别 |
| 📡 POST | `/api/vision/analyze/stream` | SSE 流式图片识别 |

---

## 🌟 鱼哥人设速览

```mermaid
graph LR
    A[👤 用户提问] --> B[🤗 共情接住情绪]
    B --> C[🔍 一句剖析本质]
    C --> D[💡 1-3 个可落地动作 + 话术示例]
    D --> E[❓ 轻量级反问推进对话]
    E --> A
```

**纪律 🚫**

- ❌ 不说"要加强沟通""要互相尊重"等套话
- ❌ 不出"作为 AI"出戏台词
- ❌ 不做兑现不了的保证
- ✅ 用"如果是我会……""不妨试试……"

---

## 💡 工程亮点

### 🎯 SSE 中文乱码治理

Spring Boot 3.x 下 `Flux<ServerSentEvent<String>>` **默认就是 UTF-8 写出**，无需"字节伪装"。
`produces` 显式 `;charset=UTF-8` 双保险。

### 🎯 EventSource 自动重连治理

浏览器原生 `EventSource` 在连接关闭时会触发 `onerror` 并自动重连 ——
通过判断 "已收到内容 → 视为正常结束 + 主动 close" 优雅收尾。

### 🎯 Vue 3 响应式陷阱避坑

```js
// ❌ 错误：修改原始引用绕过响应式
const aiMessage = { role: 'ai', content: '' }
messages.value.push(aiMessage)
aiMessage.content += chunk   // 视图不更新！

// ✅ 正确：取出 push 后的 reactive proxy
messages.value.push({ role: 'ai', content: '' })
const aiMessage = messages.value[messages.value.length - 1]
aiMessage.content += chunk
```

### 🎯 智谱 GLM 路径适配

Spring AI OpenAI Starter 默认 `/v1/...`，智谱实际为 `/api/paas/v4/...`：

```yaml
spring.ai.openai:
  base-url: https://open.bigmodel.cn
  chat.completions-path: /api/paas/v4/chat/completions
  embedding.embeddings-path: /api/paas/v4/embeddings
```

### 🎯 多模态图像识别

Spring AI 1.0.0 的 `Media` 类在 `org.springframework.ai.content` 包下（非 `chat.messages`），
使用 `glm-4v-flash` 模型即可同时支持纯文本和图片输入：

```java
Media imageMedia = new Media(mimeType, file.getResource());
chatClient.prompt()
    .user(u -> u.text(question).media(imageMedia))
    .stream().content();
```

### 🎯 ReAct Agent JSON 容错

AI 输出的 Action Input JSON 可能包含未转义的中文换行，导致 Jackson 解析失败。
在 `executeTool` 中增加 `repairJson()` 修复逻辑，先尝试原样解析，失败后自动修复重试。

---

## 🗺️ Roadmap

- [x] 💬 流式对话 + 强人设
- [x] 💾 会话与消息持久化
- [x] 🗂️ 多会话管理
- [x] 🔍 RAG 检索（可选开关）
- [x] 🤖 ReAct 智能体框架
- [x] 👁️ 图像识别智能体（glm-4v-flash）
- [x] 🏠 三卡片首页导航
- [ ] 🌐 多用户 / 鉴权
- [ ] ☁️ 容器化部署
- [ ] 📱 移动端适配

---

## 🤝 贡献

欢迎 Issue / PR！如果觉得有用请点个 ⭐。

- 📮 GitHub: https://github.com/afishing/super_agent
- 📮 Gitee: https://gitee.com/afishing/super_agent

---

<div align="center">

**Made with ❤️ by 鱼哥**

> 「谈恋爱就像调代码 —— 别急，先看 log。」

</div>
