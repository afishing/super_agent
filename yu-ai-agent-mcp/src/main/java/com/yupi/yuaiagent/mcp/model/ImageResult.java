package com.yupi.yuaiagent.mcp.model;

import lombok.Data;

/**
 * 图片搜索结果模型
 */
@Data
public class ImageResult {
    /**
     * 图片ID
     */
    private String id;

    /**
     * 摄影师页面链接
     */
    private String url;

    /**
     * 摄影师名称
     */
    private String photographer;

    /**
     * 图片链接（中等尺寸）
     */
    private String imageUrl;

    /**
     * 图片描述
     */
    private String alt;
}
