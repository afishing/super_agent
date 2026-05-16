package com.yupi.yuaiagent.tools;

import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

/**
 * 网页抓取工具，使用 Jsoup 提取网页文本内容
 */
@Slf4j
@Component
public class WebScrapeTool {

    private static final int MAX_CONTENT_LENGTH = 5000;
    private static final int TIMEOUT_MS = 10000;

    @Tool(description = "Scrape and extract text content from a web page URL. Use this to read the content of a specific webpage.")
    public String scrapeWebPage(
            @ToolParam(description = "The URL of the web page to scrape") String url
    ) {
        log.info("Scraping web page: {}", url);

        try {
            Document doc = Jsoup.connect(url)
                    .timeout(TIMEOUT_MS)
                    .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                    .get();

            String textContent = doc.body().text();

            if (textContent.length() > MAX_CONTENT_LENGTH) {
                textContent = textContent.substring(0, MAX_CONTENT_LENGTH) + "\n\n[Content truncated at " + MAX_CONTENT_LENGTH + " characters]";
            }

            return textContent;
        } catch (Exception e) {
            log.error("Error scraping web page: {}", url, e);
            return "Error scraping web page: " + e.getMessage();
        }
    }
}
