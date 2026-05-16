package com.yupi.yuaiagent.agent.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 计划步骤模型
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class PlanStep {

    /**
     * 步骤编号
     */
    private int stepNumber;

    /**
     * 步骤描述
     */
    private String description;

    /**
     * 步骤状态: PENDING, IN_PROGRESS, COMPLETED, FAILED
     */
    private String status;
}
