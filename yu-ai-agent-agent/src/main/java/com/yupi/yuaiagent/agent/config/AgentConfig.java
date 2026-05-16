package com.yupi.yuaiagent.agent.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Agent 模块配置类
 */
@Configuration
public class AgentConfig {

    /**
     * 配置 ChatClient Bean（不绑定工具，ReAct 循环中手动管理工具调用）
     */
    @Bean
    public ChatClient agentChatClient(ChatModel chatModel) {
        return ChatClient.builder(chatModel)
                .build();
    }
}
