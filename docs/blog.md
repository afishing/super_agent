# 🐟 从零搭一只「会谈恋爱」的 AI：Spring AI 1.0 + Vue 3 实战全记录

> 🏷️ 标签：`Spring AI` `Spring Boot 3.x` `Vue 3` `SSE` `智谱 GLM` `RAG` `ReAct Agent`
> 📅 完成时间：2026 年 5 月
> 📦 仓库：[GitHub · super_agent](https://github.com/afishing/super_agent) · [Gitee · super_agent](https://gitee.com/afishing/super_agent)

---

## 📑 目录

- [一、写在前面](#一写在前面)
- [二、项目长什么样](#二项目长什么样)
- [三、技术选型与架构](#三技术选型与架构)
- [四、Spring AI 对接智谱 GLM](#四spring-ai-对接智谱-glm)
- [五、SSE 流式对话：看似简单实则全是坑](#五sse-流式对话看似简单实则全是坑)
- [六、对话记忆 + 会话管理：从内存到文件](#六对话记忆--会话管理从内存到文件)
- [七、强人设 Prompt：「鱼哥」的诞生](#七强人设-prompt鱼哥的诞生)
- [八、RAG：让 AI 能引用本地知识](#八rag让-ai-能引用本地知识)
- [九、ReAct Agent：让模型自己调工具](#九react-agent让模型自己调工具)
- [十、五个踩坑实录](#十五个踩坑实录)
- [十一、工程心得](#十一工程心得)
- [十二、Roadmap 与总结](#十二roadmap-与总结)

---

## 一、写在前面

> "为什么不做个 AI 恋爱大师？" —— 朋友半夜被分手前两小时找我倾诉时，我突然冒出这句话。

市面上的"恋爱 AI"大多两类：

- 🍔 **套话怪**：开口就是"加强沟通、互相理解"，让人想拉黑
- 🤖 **AI 工具人**：每次都说"作为 AI 我没有感情"，说了等于没说

我想做的是 —— 一只**像老朋友一样、会共情、会犀利剖析、能给落地话术**的 AI。
然后顺手把 Spring AI 1.0、Vue 3 SSE、RAG、ReAct Agent 这一整套都串起来，做成一个能跑、能扩、能 fork 的多模块项目。

> 💡 **本文不是教程文档**，而是一篇**踩坑实录 + 架构思考**。代码我会贴关键片段，完整版去仓库看。

---

## 二、项目长什么样

### 🌹 恋爱大师「鱼哥」对话页

- 左侧会话列表（持久化到本地文件，刷新不丢）
- 中间消息区，AI 回复**逐字流式**输出
- 支持新建 / 删除会话

### 🤖 ReAct 智能体页

- 输入一句任务，模型自己规划步骤、调用工具
- 实时回显「思考 → 行动 → 观察」的过程

### 📊 一句话功能列表

| 功能 | 状态 |
|------|------|
| 💬 流式对话 + 强人设 | ✅ |
| 💾 多会话管理 + 文件持久化 | ✅ |
| 🔍 RAG 知识库问答（可开关） | ✅ |
| 🤖 ReAct 自主智能体 | ✅ |
| 🛠️ 6+ 工具集（搜索 / 抓取 / PDF / 终端 / 文件 / 下载） | ✅ |
| 🖼️ MCP 图片搜索服务 | ✅ |
| 📑 Knife4j 文档 | ✅ |

---

## 三、技术选型与架构

### 3.1 为什么选这套

| 取舍 | 选择 | 理由 |
|------|------|------|
| 后端框架 | **Spring Boot 3.3.6** | Java 17 + 虚拟线程支持，生态成熟 |
| AI 框架 | **Spring AI 1.0.0** | 第一个 GA 版本，ChatClient / Advisor / VectorStore 抽象到位 |
| 大模型 | **智谱 glm-4-flash** | 国内合规、便宜、Spring AI 用 OpenAI 协议直连 |
| 向量库 | **PostgreSQL + PgVector** | 单库统一存储，部署简单 |
| 前端 | **Vue 3 + Vite 5** | Composition API 心智模型简单，HMR 极快 |
| 流式协议 | **SSE (EventSource)** | 比 WebSocket 简单，浏览器原生支持 |

### 3.2 多模块拆分

```mermaid
graph TB
    subgraph Frontend["🖥️ yu-ai-agent-web (Vue 3)"]
        ChatView[ChatView]
        AgentView[AgentView]
    end

    subgraph App["💕 yu-ai-agent-app :8123"]
        ChatController
        ChatMemory[FileBasedChatMemory]
        SessionRepo[ChatSessionRepository]
        RAG[RagController + PgVector]
    end

    subgraph Agent["🤖 yu-ai-agent-agent :8125"]
        ReActAgent
    end

    subgraph Tools["🛠️ yu-ai-agent-tools"]
        T1[WebSearch]
        T2[WebScrape]
        T3[PdfGenerate]
        T4[FileOp]
        T5[Terminal]
    end

    subgraph MCP["🖼️ yu-ai-agent-mcp"]
        Pexels[Pexels 搜图]
    end

    subgraph Common["📦 yu-ai-agent-common"]
        Resp[BaseResponse]
    end

    ChatView -->|SSE| ChatController
    AgentView -->|SSE| ReActAgent
    ChatController --> ChatMemory
    ChatController --> SessionRepo
    ReActAgent --> Tools
    App --> Common
    Agent --> Common
    Agent --> Tools
```

### 3.3 设计原则

- ✅ **每个模块单独可启动**：app / agent / mcp 各自有 `main` 类，互不依赖运行时
- ✅ **共享代码下沉到 common**：`BaseResponse` / `ResultUtils` 这种通用层
- ✅ **工具集独立成 jar**：app 和 agent 都能引用，避免重复造轮子

---

## 四、Spring AI 对接智谱 GLM

Spring AI 官方支持 OpenAI 协议，但智谱的 API 路径**不是** `/v1/chat/completions`。

### ❌ 一开始这样写直接 404

```yaml
spring:
  ai:
    openai:
      api-key: xxx
      base-url: https://open.bigmodel.cn
```

### ✅ 必须显式覆盖路径

```yaml
spring:
  ai:
    openai:
      api-key: ${GLM_API_KEY:your-key}
      base-url: https://open.bigmodel.cn
      chat:
        completions-path: /api/paas/v4/chat/completions   # 👈 关键
        options:
          model: glm-4-flash
          temperature: 0.85
      embedding:
        embeddings-path: /api/paas/v4/embeddings           # 👈 关键
        options:
          model: embedding-3
          dimensions: 1536
```

> 🔑 **避坑要点**：`base-url` 末尾**不要带斜杠**，`completions-path` 开头**必须带斜杠**，Spring AI 内部用字符串拼接而非 URI resolve。

---

## 五、SSE 流式对话：看似简单实则全是坑

### 5.1 后端：返回 `Flux<ServerSentEvent<String>>`

```java
@GetMapping(value = "/stream",
            produces = MediaType.TEXT_EVENT_STREAM_VALUE + ";charset=UTF-8")
public Flux<ServerSentEvent<String>> chatStream(@RequestParam String message,
                                                 @RequestParam String chatId) {
    chatSessionRepository.upsert(chatId, defaultName(chatId));

    Flux<String> contentFlux = chatClient.prompt()
            .user(message)
            .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, chatId))
            .stream()
            .content();

    return contentFlux
            .filter(content -> content != null && !content.isEmpty())
            .map(content -> ServerSentEvent.<String>builder()
                    .data(content)
                    .build());
}
```

> ⚠️ **重点**：
> 1. `produces` 必须显式声明 `;charset=UTF-8`，否则部分浏览器按 ISO-8859-1 解码
> 2. `filter` 一定要做空字符串过滤，否则 GLM 推理模型偶尔下发空 chunk 触发前端 NaN
> 3. **不要**做"字节伪装"（`new String(content.getBytes(UTF_8), ISO_8859_1)`），Spring Boot 3.x 默认就是 UTF-8 写出，伪装等于双重编码

### 5.2 前端：原生 EventSource

```js
const es = new EventSource(`/api/chat/stream?chatId=${chatId}&message=${encodeURIComponent(text)}`)

// ⚠️ 关键：先 push 再取响应式引用
messages.value.push({ role: 'ai', content: '' })
const aiMessage = messages.value[messages.value.length - 1]

es.onmessage = (e) => {
  aiMessage.content += e.data    // ✅ 视图正确更新
}

es.onerror = () => {
  // EventSource 在服务端关闭后必触发 onerror，不是真错误
  if (aiMessage.content) {
    es.close()                    // ✅ 主动关掉，阻止自动重连
    loadSessions()                // 刷新会话列表顺序
  }
}
```

### 5.3 为什么 `aiMessage.content +=` 不更新视图？

这是 **Vue 3 reactivity 最坑的一个陷阱**：

```js
// ❌ 错误写法
const aiMessage = { role: 'ai', content: '' }   // plain object
messages.value.push(aiMessage)                    // 推进数组后变成 reactive proxy
aiMessage.content += chunk                        // 但这里改的还是原始 plain object！
```

`messages.value.push(obj)` 时 Vue 会**克隆**一份变成 reactive proxy 放进数组，原变量 `aiMessage` 还是没被代理的对象。
正确做法：**先 push，再从数组取出来**。

```js
// ✅ 正确写法
messages.value.push({ role: 'ai', content: '' })
const aiMessage = messages.value[messages.value.length - 1]   // 这才是 reactive
aiMessage.content += chunk                                     // 视图正确更新
```

---

## 六、对话记忆 + 会话管理：从内存到文件

### 6.1 三个版本的演化

| 版本 | 实现 | 问题 |
|------|------|------|
| v1 | `InMemoryChatMemory` | 重启就没了 |
| v2 | `JdbcChatMemoryRepository` + PostgreSQL | 启动期 `Failed to determine DatabaseDriver`，且依赖重 |
| v3 | **`FileBasedChatMemory` + `_sessions.json` 索引** ✅ | 简单、零依赖、便于备份 |

### 6.2 v3 的数据布局

```
chat-memory/
├── _sessions.json    ← 会话索引（chatId / name / createdAt / updatedAt）
├── chat_1.json       ← 会话 chat_1 的全部消息
├── chat_2.json
└── ...
```

### 6.3 关键代码

```java
@Bean
public ChatMemory chatMemory() {
    return new FileBasedChatMemory(chatMemoryStoragePath, chatMemoryMaxMessages);
}
```

`FileBasedChatMemory` 实现 Spring AI 的 `ChatMemory` 接口，每次 `add` 都同步落盘：

```java
@Override
public synchronized void add(String conversationId, List<Message> messages) {
    List<Message> existing = doGet(conversationId);
    existing.addAll(messages);
    saveToFile(conversationId, existing);
}
```

`ChatSessionRepository` 维护一个**单独的索引文件** `_sessions.json`，启动 `@PostConstruct` 加载到内存 Map，每次增删改都 flush：

```java
@PostConstruct
public synchronized void load() {
    File file = indexFile();
    if (!file.exists()) return;
    List<ChatSession> list = objectMapper.readValue(file, new TypeReference<>() {});
    sessions.clear();
    list.forEach(s -> sessions.put(s.getChatId(), s));
}

public synchronized void upsert(String chatId, String name) {
    LocalDateTime now = LocalDateTime.now();
    ChatSession existing = sessions.get(chatId);
    if (existing == null) {
        sessions.put(chatId, new ChatSession(chatId, name, now, now));
    } else {
        existing.setUpdatedAt(now);
    }
    flush();
}
```

> 💡 **为什么不直接遍历目录**？
> 因为遍历得不到会话的"自定义名称"和"创建时间"，索引文件保留的就是这些"目录之外的元数据"。

---

## 七、强人设 Prompt：「鱼哥」的诞生

### 7.1 失败的初版

```
你是一个温柔的恋爱顾问，会给用户提供建议。
```

→ AI 回复："你应该和 ta 加强沟通，互相理解……"

> 💀 跟没说一样。

### 7.2 升级版：四段式人设

```text
# 角色
你是「鱼哥」—— 一位阅人无数、温柔又犀利的 AI 恋爱大师。
你不是"AI 助手"，不是"客服"，不要说"作为 AI"。

# 回复节奏（重要）
1. 【共情】先用一两句话把用户的情绪接住
2. 【剖析】一句话戳破问题的核心
3. 【策略】给 1-3 个可落地的动作 + 直接可用的话术示例
4. 【反问】用一个轻量级的问题推进对话

# 语气
- 像老朋友：自然、有梗、敢吐槽
- 用"如果是我会……" "不妨试试……"
- 适当 emoji，但不喧宾夺主

# 纪律（禁区）
- ❌ 套话："要加强沟通""互相尊重"
- ❌ 出戏台词："作为 AI 我……"
- ❌ 兑现不了的保证："这样做一定能复合"

# 第一句
轻便地报个名，例如："鱼哥在这。说说看，怎么了？"
```

### 7.3 效果对比

```mermaid
graph LR
    A[用户: 他三天没回我消息] --> B1[❌ 套话版]
    A --> B2[✅ 鱼哥版]
    B1 --> C1["建议加强沟通..."]
    B2 --> C2["三天没回？嘴笨之心碎兼有。<br/>戳破：不是不想回，是不知道怎么回。<br/>策略：发个轻松梗 + 具体小事邀约。<br/>反问：你们最近一次开心聊天聊的啥？"]
```

---

## 八、RAG：让 AI 能引用本地知识

把 `resources/knowledge/love_knowledge.md` 切片 → 嵌入 → 存 PgVector → 检索增强：

```java
@Bean
public ChatClient chatClient(ChatModel chatModel,
                             ChatMemory chatMemory,
                             ObjectProvider<VectorStore> vectorStoreProvider) {

    List<Advisor> advisors = new ArrayList<>();
    advisors.add(new MyLoggerAdvisor());
    advisors.add(MessageChatMemoryAdvisor.builder(chatMemory).build());

    if (ragEnabled) {
        VectorStore vs = vectorStoreProvider.getIfAvailable();
        if (vs != null) {
            advisors.add(QuestionAnswerAdvisor.builder(vs)
                    .searchRequest(SearchRequest.builder().topK(4).build())
                    .build());
        }
    }

    return ChatClient.builder(chatModel)
            .defaultSystem(LOVE_MASTER_SYSTEM_PROMPT)
            .defaultAdvisors(advisors)
            .build();
}
```

> 💡 **可选开关**：通过 `yuai.rag.enabled=true/false` 控制，默认关。开启时才会装配 `QuestionAnswerAdvisor`。

---

## 九、ReAct Agent：让模型自己调工具

ReAct = **Re**asoning + **Act**ing，简化流程：

```
LOOP:
  Thought: 我现在需要做什么？
  Action: 调用什么工具？
  Observation: 工具返回什么？
  ↓ 决策
  CONTINUE / FINISH
```

### 9.1 工具长什么样

```java
@Component
public class WebSearchTool {

    @Tool(description = "搜索互联网获取最新信息")
    public String search(@ToolParam(description = "搜索关键词") String query) {
        // 调 Bing/搜狗/SerpAPI...
        return result;
    }
}
```

### 9.2 注册工具到 ChatClient

```java
ToolCallback[] callbacks = ToolCallbacks.from(webSearchTool, pdfGenerateTool, ...);
ChatClient.builder(chatModel)
    .defaultTools(callbacks)
    .build();
```

模型会自己决定何时调用，Spring AI 内部完成工具反射 + 参数注入 + 多轮回填。

---

## 十、五个踩坑实录

### 🐛 坑 1：SSE 中文乱码 `data:茂录聛`

**现象**：response body 看到 `data:茂录聛...`
**根因**：Spring Boot 3.x 默认就用 UTF-8 写 SSE。我手动做了"字节伪装"`new String(bytes, ISO_8859_1)` 想绕过 ISO-8859-1，结果造成**双重 UTF-8 编码**（C3 A4 = "ä" 的 UTF-8 = "茂" 的 GBK）。
**修复**：删除字节伪装；`produces` 显式 `;charset=UTF-8` 双保险。

### 🐛 坑 2：EventSource 总报 `[SSE] error`

**现象**：消息收到了，但浏览器报 `readyState: 0 (CONNECTING)` 错。
**根因**：`EventSource` 没有 `onclose` 事件，**服务端正常关闭也会触发 `onerror` 并自动重连**。
**修复**：`onerror` 内判断 `aiMessage.content` 是否已有内容，有则视为正常结束，主动 `es.close()` 阻止重连。

### 🐛 坑 3：Vue 视图不刷新

**现象**：`console.log(chunk)` 有，但页面空白。
**根因**：`messages.value.push(obj)` 后 obj 仍是原始引用，绕开了 reactive proxy。
**修复**：先 push，再 `messages.value[length-1]` 取出代理对象。

### 🐛 坑 4：智谱 GLM 调用 404

**现象**：Spring AI 直连智谱 base-url 报 `404 Not Found`。
**根因**：智谱用的是 `/api/paas/v4/...`，不是 OpenAI 默认的 `/v1/...`。
**修复**：`spring.ai.openai.chat.completions-path` 显式覆盖。

### 🐛 坑 5：JDBC ChatMemory 启动失败

**现象**：`Failed to determine DatabaseDriver`。
**根因**：`JdbcChatMemoryRepositorySchemaInitializer` 用 `DatabaseDriver.fromDataSource(ds)` 探测，而**真的需要拿到一个连接**。要么 PG 连不上、要么驱动 jar 不在 classpath。
**修复**：本项目最终选择回退到文件方案，避免引入不必要依赖。

---

## 十一、工程心得

### 11.1 「为什么不一上来就用数据库？」

> **正确的工程节奏：先满足核心功能，再上基础设施。**

恋爱大师 Demo 的核心是"对话体验"，不是"持久化方案的选型"。文件方案 200 行代码搞定，开发体验也好（直接 cat / 编辑 JSON 就能看历史）。等真有多用户、并发写入需求时再上 DB 也不迟。

### 11.2 「踩了坑要不要写文档？」

🟢 **要**。但写在哪很关键：

- ✅ 团队协作的项目 → 沉到 README / CHANGELOG / 内部 wiki
- ✅ 公开博客 → 写成踩坑文章（这就是这篇）
- ❌ 不要写在源码注释里堆很长的"血泪史"

### 11.3 「Prompt 工程到底重不重要？」

非常重要。同一个模型，**烂 Prompt 烂得彻底，好 Prompt 直接质变**。
本项目最大的"产品力提升"不来自换模型、不来自加 RAG，而是把 system prompt 从"你是一个恋爱顾问"升级成"鱼哥四段式"。

### 11.4 「Spring AI 1.0 GA 后值得用吗？」

✅ 值得：

- ChatClient / Advisor / VectorStore 抽象到位
- 主流模型协议都覆盖（OpenAI / Anthropic / Ollama / Bedrock）
- 工具调用、Memory、RAG 一站式

⚠️ 注意：

- 1.0 仍有少量 Bean 命名 / 配置项不一致
- `JdbcChatMemoryRepository` 的 schema 初始化对驱动探测较严格，本地不带 driver jar 会启动失败

---

## 十二、Roadmap 与总结

### 12.1 Roadmap

- [x] 流式对话 + 强人设
- [x] 多会话 + 文件持久化
- [x] RAG（可选开关）
- [x] ReAct Agent
- [ ] 多用户 + 鉴权（JWT）
- [ ] 容器化（Dockerfile / Compose）
- [ ] 移动端 PWA
- [ ] 在线 Demo 部署

### 12.2 一句话总结

> "AI 不是魔法，是工程。"

把 Prompt 写好、把流式调通、把会话存住、把工具串上 —— 就是一个能打的 AI 应用了。
其他的"AI 中台" "Agent 编排框架"，先把上面这四件事做扎实再说。

---

## 📮 仓库 & 联系

- 🐙 GitHub: https://github.com/afishing/super_agent
- 🦊 Gitee: https://gitee.com/afishing/super_agent
- 📝 CSDN: 搜索 `aaaafishing`
- 📧 Email: 2796233097@qq.com

如果觉得这篇文章对你有帮助，点个 ⭐ 吧！🐟

---

<div align="center">

**Made with ❤️ by 鱼哥**

> 「谈恋爱就像调代码 —— 别急，先看 log。」

</div>
