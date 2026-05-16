package com.yupi.yuaiagent.agent.model;

import lombok.Data;

import java.util.List;

/**
 * 智能体状态模型，跟踪 ReAct 循环的完整状态
 */
@Data
public class AgentState {

    /**
     * 任务唯一ID
     */
    private String taskId;

    /**
     * 用户目标
     */
    private String userGoal;

    /**
     * 执行计划步骤
     */
    private List<PlanStep> plan;

    /**
     * 推理历史记录
     */
    private List<ThoughtRecord> history;

    /**
     * 当前执行步骤索引
     */
    private int currentStep;

    /**
     * 最大迭代次数
     */
    private int maxIterations = 20;

    /**
     * 是否已完成
     */
    private boolean completed;

    /**
     * 最终答案
     */
    private String finalAnswer;
}
