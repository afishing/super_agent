package com.yupi.yuaiagent.agent.model;

import lombok.Builder;
import lombok.Data;

/**
 * 推理记录，记录 ReAct 循环中每一步的思考过程
 */
@Data
@Builder
public class ThoughtRecord {

    /**
     * 迭代次数
     */
    private int iteration;

    /**
     * 思考内容
     */
    private String thought;

    /**
     * 执行的动作（工具名或 FINISH）
     */
    private String action;

    /**
     * 动作输入参数
     */
    private String actionInput;

    /**
     * 观察结果
     */
    private String observation;
}
