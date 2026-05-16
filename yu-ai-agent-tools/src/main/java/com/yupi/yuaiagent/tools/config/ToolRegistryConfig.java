package com.yupi.yuaiagent.tools.config;

import com.yupi.yuaiagent.tools.*;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 工具注册配置，将所有工具 Bean 统一暴露为 ToolCallback 数组
 */
@Configuration
public class ToolRegistryConfig {

    @Bean
    public ToolCallback[] allToolCallbacks(
            WebSearchTool webSearchTool,
            WebScrapeTool webScrapeTool,
            FileOperationTool fileOperationTool,
            TerminalTool terminalTool,
            ResourceDownloadTool resourceDownloadTool,
            PdfGenerateTool pdfGenerateTool
    ) {
        return ToolCallbacks.from(
                webSearchTool,
                webScrapeTool,
                fileOperationTool,
                terminalTool,
                resourceDownloadTool,
                pdfGenerateTool
        );
    }
}
