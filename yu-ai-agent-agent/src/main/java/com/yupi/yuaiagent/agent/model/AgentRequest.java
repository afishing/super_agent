package com.yupi.yuaiagent.agent.model;

import lombok.Data;

/**
 * 智能体请求模型
 */
@Data
public class AgentRequest {

    /**
     * 用户目标/任务描述
     */
    private String goal;
}
