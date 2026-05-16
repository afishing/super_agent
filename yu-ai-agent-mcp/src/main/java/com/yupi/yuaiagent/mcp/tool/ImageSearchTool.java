package com.yupi.yuaiagent.mcp.tool;

import com.yupi.yuaiagent.mcp.service.PexelsImageSearchService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

/**
 * 图片搜索 MCP 工具
 */
@Component
@Slf4j
public class ImageSearchTool {

    private final PexelsImageSearchService pexelsService;

    public ImageSearchTool(PexelsImageSearchService pexelsService) {
        this.pexelsService = pexelsService;
    }

    @Tool(description = "Search for images on Pexels by keyword. Returns a list of image URLs and metadata.")
    public String searchImages(
            @ToolParam(description = "The search keyword for finding images") String query,
            @ToolParam(description = "Number of images to return, between 1 and 10") int count
    ) {
        if (count < 1) count = 1;
        if (count > 10) count = 10;
        log.info("MCP Tool: searchImages called with query={}, count={}", query, count);
        return pexelsService.searchImages(query, count);
    }
}
