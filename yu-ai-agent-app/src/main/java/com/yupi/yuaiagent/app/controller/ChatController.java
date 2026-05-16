package com.yupi.yuaiagent.app.controller;

import com.yupi.yuaiagent.app.model.ChatRequest;
import com.yupi.yuaiagent.app.model.ChatSession;
import com.yupi.yuaiagent.app.model.LoveReport;
import com.yupi.yuaiagent.app.repository.ChatSessionRepository;
import com.yupi.yuaiagent.common.model.BaseResponse;
import com.yupi.yuaiagent.common.model.ResultUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;

/**
 * AI 恋爱大师对话控制器
 */
@RestController
@RequestMapping("/api/chat")
@Tag(name = "AI 恋爱大师")
@Slf4j
@RequiredArgsConstructor
public class ChatController {

    private final ChatClient chatClient;
    private final ChatMemory chatMemory;
    private final ChatSessionRepository chatSessionRepository;

    /**
     * 普通对话（同步返回完整响应）
     */
    @PostMapping
    @Operation(summary = "普通对话")
    public BaseResponse<String> chat(@RequestBody ChatRequest chatRequest) {
        chatSessionRepository.upsert(chatRequest.getChatId(), defaultName(chatRequest.getChatId()));
        String response = chatClient.prompt()
                .user(chatRequest.getMessage())
                .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, chatRequest.getChatId()))
                .call()
                .content();
        return ResultUtils.success(response);
    }

    /**
     * SSE 流式对话
     * 注意：produces 显式声明 charset=UTF-8，避免出现 data:茂录聛 之类的双重编码乱码。
     * 不要再做 UTF-8→ISO-8859-1 的"字节伪装"，Spring Boot 3.x 默认已用 UTF-8 写出 SSE。
     */
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE + ";charset=UTF-8")
    @Operation(summary = "SSE 流式对话")
    public Flux<ServerSentEvent<String>> chatStream(@RequestParam String message,
                                                     @RequestParam String chatId) {
        // 首次发消息时懒创建会话；已存在则刷新 updated_at
        chatSessionRepository.upsert(chatId, defaultName(chatId));
        Flux<String> contentFlux = chatClient.prompt()
                .user(message)
                .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, chatId))
                .stream()
                .content();
        return contentFlux
                // 过滤掉 null / 空 chunk，避免误导前端、减少无效 SSE 帧
                .filter(content -> content != null && !content.isEmpty())
                .map(content -> ServerSentEvent.<String>builder().data(content).build());
    }

    /**
     * 生成恋爱报告（结构化输出）
     */
    @PostMapping("/report")
    @Operation(summary = "生成恋爱报告")
    public BaseResponse<LoveReport> chatReport(@RequestBody ChatRequest chatRequest) {
        LoveReport loveReport = chatClient.prompt()
                .user(chatRequest.getMessage())
                .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, chatRequest.getChatId()))
                .call()
                .entity(LoveReport.class);
        return ResultUtils.success(loveReport);
    }

    // ======================== 会话管理接口 ========================

    /**
     * 获取全部会话列表（按更新时间倒序）
     */
    @GetMapping("/sessions")
    @Operation(summary = "会话列表")
    public BaseResponse<List<ChatSession>> listSessions() {
        return ResultUtils.success(chatSessionRepository.findAll());
    }

    /**
     * 创建会话（前端"新建对话"按钮调用）
     */
    @PostMapping("/sessions")
    @Operation(summary = "创建会话")
    public BaseResponse<ChatSession> createSession(@RequestBody ChatSession req) {
        String chatId = req.getChatId();
        String name = (req.getName() == null || req.getName().isBlank())
                ? defaultName(chatId) : req.getName();
        chatSessionRepository.upsert(chatId, name);
        return ResultUtils.success(chatSessionRepository.findById(chatId).orElse(null));
    }

    /**
     * 拉取某会话的全部历史消息
     */
    @GetMapping("/sessions/{chatId}/messages")
    @Operation(summary = "会话历史消息")
    public BaseResponse<List<Map<String, String>>> listMessages(@PathVariable String chatId) {
        List<Message> messages = chatMemory.get(chatId);
        List<Map<String, String>> result = messages.stream()
                .filter(m -> m.getMessageType() == MessageType.USER || m.getMessageType() == MessageType.ASSISTANT)
                .map(m -> Map.of(
                        "role", m.getMessageType() == MessageType.USER ? "user" : "ai",
                        "content", extractText(m)))
                .toList();
        return ResultUtils.success(result);
    }

    /**
     * 删除会话（连同其消息记录一并清理）
     */
    @DeleteMapping("/sessions/{chatId}")
    @Operation(summary = "删除会话")
    public BaseResponse<String> deleteSession(@PathVariable String chatId) {
        chatMemory.clear(chatId);
        chatSessionRepository.delete(chatId);
        return ResultUtils.success("Session deleted: " + chatId);
    }

    /**
     * 兼容旧前端：仅清空会话消息记忆，不删会话
     */
    @DeleteMapping("/memory/{chatId}")
    @Operation(summary = "清除对话记忆")
    public BaseResponse<String> clearMemory(@PathVariable String chatId) {
        chatMemory.clear(chatId);
        return ResultUtils.success("Memory cleared for chat: " + chatId);
    }

    private static String defaultName(String chatId) {
        // chat_1 -> 对话 1
        if (chatId != null && chatId.startsWith("chat_")) {
            return "对话 " + chatId.substring("chat_".length());
        }
        return chatId == null ? "新对话" : chatId;
    }

    private static String extractText(Message m) {
        if (m instanceof UserMessage um) {
            return um.getText();
        }
        if (m instanceof AssistantMessage am) {
            return am.getText();
        }
        return m.getText();
    }
}
