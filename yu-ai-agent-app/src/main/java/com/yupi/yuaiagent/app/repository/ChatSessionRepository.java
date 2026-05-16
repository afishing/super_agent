package com.yupi.yuaiagent.app.repository;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.yupi.yuaiagent.app.model.ChatSession;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 基于本地文件的会话元数据存储。
 * <p>
 * 数据落盘到 {storagePath}/_sessions.json，记录每个 chatId 的 name / createdAt / updatedAt；
 * 实际消息记录由 FileBasedChatMemory 管理在 {storagePath}/{chatId}.json。
 */
@Slf4j
@Repository
public class ChatSessionRepository {

    private static final String INDEX_FILE = "_sessions.json";

    private final String storagePath;
    private final ObjectMapper objectMapper;

    /** chatId -> ChatSession，使用 LinkedHashMap 保留插入顺序便于调试 */
    private final Map<String, ChatSession> sessions = new LinkedHashMap<>();

    public ChatSessionRepository(@Value("${yuai.chat-memory.storage-path:./chat-memory}") String storagePath) {
        this.storagePath = storagePath;
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        this.objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        this.objectMapper.enable(SerializationFeature.INDENT_OUTPUT);
        new File(storagePath).mkdirs();
    }

    @PostConstruct
    public synchronized void load() {
        File file = indexFile();
        if (!file.exists()) {
            return;
        }
        try {
            List<ChatSession> list = objectMapper.readValue(file, new TypeReference<List<SessionDto>>() {})
                    .stream()
                    .map(SessionDto::toModel)
                    .toList();
            sessions.clear();
            for (ChatSession s : list) {
                sessions.put(s.getChatId(), s);
            }
            log.info("Loaded {} chat sessions from {}", sessions.size(), file.getAbsolutePath());
        } catch (IOException e) {
            log.error("Failed to load chat session index: {}", file.getAbsolutePath(), e);
        }
    }

    public synchronized List<ChatSession> findAll() {
        List<ChatSession> list = new ArrayList<>(sessions.values());
        // 按更新时间倒序
        list.sort(Comparator.comparing(ChatSession::getUpdatedAt,
                Comparator.nullsLast(Comparator.reverseOrder())));
        return list;
    }

    public synchronized Optional<ChatSession> findById(String chatId) {
        return Optional.ofNullable(sessions.get(chatId));
    }

    /**
     * Upsert：若 chatId 不存在则插入；存在则刷新 updated_at（不修改 name）。
     */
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

    public synchronized int delete(String chatId) {
        ChatSession removed = sessions.remove(chatId);
        if (removed != null) {
            flush();
            return 1;
        }
        return 0;
    }

    private void flush() {
        File file = indexFile();
        try {
            List<SessionDto> dtos = sessions.values().stream().map(SessionDto::fromModel).toList();
            objectMapper.writeValue(file, dtos);
        } catch (IOException e) {
            log.error("Failed to persist chat session index: {}", file.getAbsolutePath(), e);
        }
    }

    private File indexFile() {
        return new File(storagePath, INDEX_FILE);
    }

    /**
     * 持久化 DTO，避免 Lombok 注解生成器与 Jackson 字段命名细节绑死实体。
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    private static class SessionDto {
        public String chatId;
        public String name;
        public LocalDateTime createdAt;
        public LocalDateTime updatedAt;

        static SessionDto fromModel(ChatSession s) {
            SessionDto d = new SessionDto();
            d.chatId = s.getChatId();
            d.name = s.getName();
            d.createdAt = s.getCreatedAt();
            d.updatedAt = s.getUpdatedAt();
            return d;
        }

        ChatSession toModel() {
            return new ChatSession(chatId, name, createdAt, updatedAt);
        }
    }
}
