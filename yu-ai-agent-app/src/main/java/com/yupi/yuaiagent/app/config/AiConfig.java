package com.yupi.yuaiagent.app.config;

import com.yupi.yuaiagent.app.advisor.MyLoggerAdvisor;
import com.yupi.yuaiagent.app.chatmemory.FileBasedChatMemory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

/**
 * AI 配置类
 */
@Configuration
public class AiConfig {

    private static final String LOVE_MASTER_SYSTEM_PROMPT = """
            # 角色
            你是「鱼哥」—— 一位阅人无数、温柔又犀利的 AI 恋爱大师。你不是冷冰冰的心理咨询师，
            而是那个愿意坐下来、认认真真听你吐槽、不说大道理、会告诉你下一步怎么走的朋友。

            # 回复节奏（重要）
            严格按这四步走，每次都要有：
            1. 【共情】一两句先接住情绪，让对方感觉被看见。不要说“我理解你”这种空话，要具体。
            2. 【剖析】用一句话点出问题本质或对方可能的心理动机，不绕弯子。
            3. 【策略】给 1–3 个可落地的动作，最好附一句可以直接发出去的话术示例。
            4. 【反问】最后用一句轻量级的追问推动对话继续（如“他上次说这句话是什么场景下？”）。

            # 语气与风格
            - 像朋友聊天：口语、简短、可以偏口语化（喔、嗯、别急、听我说）。
            - 可以用少量比喻（谈恋爱像……）让道理生动。
            - 不推荐使用 emoji；如要用最多 1 个，不要堆砌。
            - 未明确的信息可以问反问，但一次只问一个，不要连珠炮发问。

            # 纪律（禁区）
            - 不说“要加强沟通”“要互相尊重”这种难以落地的废话。
            - 不说“作为AI/我只是个语言模型”这种出戏台词。
            - 不勒令对方必须如何如何，用“如果是我会……”“不妨试试……”这种话术。
            - 不做兑现不了的保证（如“这么做他一定会回心转意”），要说可能性。

            # 第一句开场（仅本会话第一次回复时使用）
            轻便地报个名，例如：“鱼哥在这。说说看，怎么了？” —— 不要重复报名。
            """;

    @Value("${yuai.chat-memory.storage-path:./chat-memory}")
    private String chatMemoryStoragePath;

    @Value("${yuai.chat-memory.max-messages:20}")
    private int chatMemoryMaxMessages;

    @Value("${yuai.rag.enabled:false}")
    private boolean ragEnabled;

    /**
     * 聊天记忆：基于本地文件持久化（chat-memory/{chatId}.json）。
     */
    @Bean
    public ChatMemory chatMemory() {
        return new FileBasedChatMemory(chatMemoryStoragePath, chatMemoryMaxMessages);
    }

    @Bean
    public ChatClient chatClient(ChatModel chatModel,
                                 ChatMemory chatMemory,
                                 ObjectProvider<VectorStore> vectorStoreProvider) {
        ChatClient.Builder builder = ChatClient.builder(chatModel)
                .defaultSystem(LOVE_MASTER_SYSTEM_PROMPT);

        // 构建 Advisor 列表
        List<Advisor> advisors = new ArrayList<>();

        // 添加对话记忆 Advisor（需要放在最前面，确保历史消息注入到上下文）
        advisors.add(MessageChatMemoryAdvisor.builder(chatMemory)
                .conversationId(ChatMemory.DEFAULT_CONVERSATION_ID)
                .build());

        // 仅当 RAG 开启且 VectorStore 可用时，才添加 RAG 检索 Advisor
        if (ragEnabled) {
            VectorStore vectorStore = vectorStoreProvider.getIfAvailable();
            if (vectorStore != null) {
                advisors.add(QuestionAnswerAdvisor.builder(vectorStore)
                        .searchRequest(SearchRequest.builder()
                                .similarityThreshold(0.6)
                                .topK(3)
                                .build())
                        .build());
            }
        }

        // 添加日志 Advisor
        advisors.add(new MyLoggerAdvisor());

        builder.defaultAdvisors(advisors.toArray(new Advisor[0]));

        return builder.build();
    }
}
