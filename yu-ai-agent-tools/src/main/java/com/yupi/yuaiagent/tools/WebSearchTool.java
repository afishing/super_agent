package com.yupi.yuaiagent.tools;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.util.List;
import java.util.Map;

/**
 * Web 搜索工具，使用 SearchAPI 进行互联网搜索
 */
@Slf4j
@Component
public class WebSearchTool {

    private final RestTemplate restTemplate;

    @Value("${yuai.search-api.key:}")
    private String searchApiKey;

    public WebSearchTool(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    @Tool(description = "Search the internet for information using SearchAPI. Use this when you need to find current information or answers to questions.")
    public String searchWeb(
            @ToolParam(description = "The search query") String query
    ) {
        log.info("Searching web for: {}", query);

        if (searchApiKey == null || searchApiKey.isEmpty() || "your-search-api-key".equals(searchApiKey)) {
            return "Error: SearchAPI key is not configured. Please set the yuai.search-api.key property.";
        }

        try {
            String url = "https://www.searchapi.io/api/v1/search?engine=google&q={q}&api_key={apiKey}";
            Map<String, String> params = Map.of(
                    "q", query,
                    "apiKey", searchApiKey
            );

            @SuppressWarnings("unchecked")
            Map<String, Object> response = restTemplate.getForObject(url, Map.class, params);

            if (response == null) {
                return "Error: No response received from SearchAPI.";
            }

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> organicResults = (List<Map<String, Object>>) response.get("organic_results");

            if (organicResults == null || organicResults.isEmpty()) {
                return "No search results found for query: " + query;
            }

            StringBuilder result = new StringBuilder();
            int count = Math.min(5, organicResults.size());
            for (int i = 0; i < count; i++) {
                Map<String, Object> item = organicResults.get(i);
                result.append(String.format("%d. %s\n", i + 1, item.getOrDefault("title", "No title")));
                result.append(String.format("   %s\n", item.getOrDefault("snippet", "No snippet")));
                if (item.containsKey("link")) {
                    result.append(String.format("   Link: %s\n", item.get("link")));
                }
                result.append("\n");
            }

            return result.toString();
        } catch (Exception e) {
            log.error("Error searching web for query: {}", query, e);
            return "Error performing web search: " + e.getMessage();
        }
    }
}
