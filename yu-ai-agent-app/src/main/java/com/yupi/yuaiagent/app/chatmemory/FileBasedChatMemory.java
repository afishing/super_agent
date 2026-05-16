package com.yupi.yuaiagent.app.chatmemory;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 基于文件的对话记忆持久化实现
 * <p>
 * 使用 Jackson JSON 序列化将对话历史存储到本地文件中。
 * 支持 conversationId 隔离和消息窗口限制。
 * <p>
 * 线程安全：通过 synchronized 关键字保证并发安全。
 */
@Slf4j
public class FileBasedChatMemory implements ChatMemory {

    private final String storagePath;
    private final int maxMessages;
    private final ObjectMapper objectMapper;

    public FileBasedChatMemory(String storagePath, int maxMessages) {
        this.storagePath = storagePath;
        this.maxMessages = maxMessages;
        this.objectMapper = new ObjectMapper();
        this.objectMapper.enable(SerializationFeature.INDENT_OUTPUT);
        // 创建存储目录
        new File(storagePath).mkdirs();
    }

    @Override
    public synchronized void add(String conversationId, List<Message> messages) {
        List<Message> existing = doGet(conversationId);
        existing.addAll(messages);
        saveToFile(conversationId, existing);
    }

    @Override
    public synchronized List<Message> get(String conversationId) {
        List<Message> allMessages = doGet(conversationId);
        // 应用消息窗口限制，保留最后 maxMessages 条消息
        if (maxMessages > 0 && allMessages.size() > maxMessages) {
            return new ArrayList<>(allMessages.subList(allMessages.size() - maxMessages, allMessages.size()));
        }
        return allMessages;
    }

    @Override
    public synchronized void clear(String conversationId) {
        File file = getFile(conversationId);
        if (file.exists()) {
            boolean deleted = file.delete();
            if (deleted) {
                log.info("Cleared chat memory for conversation: {}", conversationId);
            } else {
                log.warn("Failed to delete chat memory file for conversation: {}", conversationId);
            }
        }
    }

    /**
     * 内部获取方法，不应用窗口限制
     */
    private List<Message> doGet(String conversationId) {
        File file = getFile(conversationId);
        if (!file.exists()) {
            return new ArrayList<>();
        }
        try {
            List<MessageDto> dtos = objectMapper.readValue(file, new TypeReference<>() {});
            List<Message> messages = new ArrayList<>(dtos.size());
            for (MessageDto dto : dtos) {
                Message message = toMessage(dto);
                if (message != null) {
                    messages.add(message);
                }
            }
            return messages;
        } catch (IOException e) {
            log.error("Failed to read chat memory for conversation: {}", conversationId, e);
            return new ArrayList<>();
        }
    }

    private void saveToFile(String conversationId, List<Message> messages) {
        File file = getFile(conversationId);
        try {
            List<MessageDto> dtos = new ArrayList<>(messages.size());
            for (Message message : messages) {
                dtos.add(toDto(message));
            }
            objectMapper.writeValue(file, dtos);
        } catch (IOException e) {
            log.error("Failed to save chat memory for conversation: {}", conversationId, e);
        }
    }

    private File getFile(String conversationId) {
        return new File(storagePath, conversationId + ".json");
    }

    /**
     * 将 Message 转换为可序列化的 DTO
     */
    private MessageDto toDto(Message message) {
        MessageDto dto = new MessageDto();
        dto.setMessageType(message.getMessageType().getValue());
        dto.setTextContent(message.getText());
        dto.setMetadata(message.getMetadata() != null ? new HashMap<>(message.getMetadata()) : new HashMap<>());
        return dto;
    }

    /**
     * 将 DTO 转换回 Message 对象
     */
    private Message toMessage(MessageDto dto) {
        String type = dto.getMessageType();
        String text = dto.getTextContent();
        Map<String, Object> metadata = dto.getMetadata() != null ? dto.getMetadata() : Collections.emptyMap();

        if (MessageType.USER.getValue().equals(type)) {
            return UserMessage.builder()
                    .text(text)
                    .metadata(metadata)
                    .build();
        } else if (MessageType.ASSISTANT.getValue().equals(type)) {
            return new AssistantMessage(text, metadata);
        } else if (MessageType.SYSTEM.getValue().equals(type)) {
            return SystemMessage.builder()
                    .text(text)
                    .metadata(metadata)
                    .build();
        } else if (MessageType.TOOL.getValue().equals(type)) {
            // Tool messages are complex; store as UserMessage for context continuity
            log.warn("Unsupported message type '{}' for deserialization, storing as UserMessage", type);
            return UserMessage.builder()
                    .text(text)
                    .metadata(metadata)
                    .build();
        } else {
            log.warn("Unknown message type '{}' for deserialization, storing as UserMessage", type);
            return UserMessage.builder()
                    .text(text)
                    .metadata(metadata)
                    .build();
        }
    }

    /**
     * 消息 DTO，用于 JSON 序列化/反序列化
     */
    private static class MessageDto {
        private String messageType;
        private String textContent;
        private Map<String, Object> metadata;

        public String getMessageType() {
            return messageType;
        }

        public void setMessageType(String messageType) {
            this.messageType = messageType;
        }

        public String getTextContent() {
            return textContent;
        }

        public void setTextContent(String textContent) {
            this.textContent = textContent;
        }

        public Map<String, Object> getMetadata() {
            return metadata;
        }

        public void setMetadata(Map<String, Object> metadata) {
            this.metadata = metadata;
        }
    }
}
