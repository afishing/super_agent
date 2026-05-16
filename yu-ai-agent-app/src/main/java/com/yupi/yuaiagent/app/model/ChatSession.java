package com.yupi.yuaiagent.app.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 聊天会话元数据
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChatSession {

    private String chatId;

    private String name;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
