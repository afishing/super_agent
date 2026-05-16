package com.yupi.yuaiagent.app.model;

import lombok.Data;

import java.util.List;

/**
 * 恋爱报告结构化输出
 */
@Data
public class LoveReport {

    /**
     * 报告标题
     */
    private String title;

    /**
     * 情感概况
     */
    private String summary;

    /**
     * 存在的问题
     */
    private List<String> problems;

    /**
     * 建议
     */
    private List<String> suggestions;

    /**
     * 感情健康度评分 1-100
     */
    private int score;

    /**
     * 未来展望
     */
    private String outlook;
}
