package com.yupi.yuaiagent.mcp.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yupi.yuaiagent.mcp.model.ImageResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Pexels 图片搜索服务
 */
@Service
@Slf4j
public class PexelsImageSearchService {

    @Value("${yuai.pexels.key:your-pexels-api-key}")
    private String pexelsApiKey;

    private static final String PEXELS_API_URL = "https://api.pexels.com/v1/search";

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final RestTemplate restTemplate = new RestTemplate();

    /**
     * 搜索图片
     *
     * @param query 搜索关键词
     * @param count 返回数量（1-10）
     * @return 图片结果列表的 JSON 字符串
     */
    public String searchImages(String query, int count) {
        if (pexelsApiKey == null || pexelsApiKey.isEmpty() || "your-pexels-api-key".equals(pexelsApiKey)) {
            log.warn("Pexels API key not configured");
            return errorResult("Pexels API key not configured. Please set yuai.pexels.key in application.yml or PEXELS_API_KEY environment variable.");
        }

        try {
            String url = PEXELS_API_URL + "?query=" + query + "&per_page=" + count;

            HttpHeaders headers = new HttpHeaders();
            headers.set("Authorization", pexelsApiKey);

            HttpEntity<String> entity = new HttpEntity<>(headers);

            log.info("Searching Pexels images: query={}, count={}", query, count);
            ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.GET, entity, String.class);

            if (response.getBody() == null) {
                log.warn("Pexels API returned null response");
                return errorResult("Pexels API returned empty response.");
            }

            List<ImageResult> results = parsePexelsResponse(response.getBody());
            log.info("Found {} images from Pexels", results.size());

            return objectMapper.writeValueAsString(results);
        } catch (Exception e) {
            log.error("Failed to search images from Pexels: {}", e.getMessage(), e);
            return errorResult("Failed to search images: " + e.getMessage());
        }
    }

    /**
     * 解析 Pexels API 响应
     */
    @SuppressWarnings("unchecked")
    private List<ImageResult> parsePexelsResponse(String responseBody) {
        List<ImageResult> results = new ArrayList<>();
        try {
            Map<String, Object> responseMap = objectMapper.readValue(responseBody, Map.class);
            List<Map<String, Object>> photos = (List<Map<String, Object>>) responseMap.get("photos");

            if (photos == null) {
                return results;
            }

            for (Map<String, Object> photo : photos) {
                ImageResult result = new ImageResult();
                result.setId(String.valueOf(photo.get("id")));
                result.setUrl((String) photo.get("url"));
                result.setPhotographer((String) photo.get("photographer"));
                result.setAlt((String) photo.get("alt"));

                // Extract medium size image URL from src map
                Map<String, String> src = (Map<String, String>) photo.get("src");
                if (src != null) {
                    result.setImageUrl(src.get("medium"));
                }

                results.add(result);
            }
        } catch (JsonProcessingException e) {
            log.error("Failed to parse Pexels response: {}", e.getMessage(), e);
        }
        return results;
    }

    /**
     * 生成错误结果 JSON
     */
    private String errorResult(String message) {
        try {
            return objectMapper.writeValueAsString(Map.of("error", message));
        } catch (JsonProcessingException e) {
            return "{\"error\":\"" + message.replace("\"", "'") + "\"}";
        }
    }
}
