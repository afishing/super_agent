package com.yupi.yuaiagent.app.model;

import lombok.Data;

/**
 * 对话请求
 */
@Data
public class ChatRequest {

    private String message;

    private String chatId;
}
