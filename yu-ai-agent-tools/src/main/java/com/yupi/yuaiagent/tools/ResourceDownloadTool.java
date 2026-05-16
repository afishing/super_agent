package com.yupi.yuaiagent.tools;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

/**
 * 资源下载工具，从 URL 下载文件到本地
 */
@Slf4j
@Component
public class ResourceDownloadTool {

    private static final int CONNECT_TIMEOUT = 15000;
    private static final int READ_TIMEOUT = 30000;

    @Tool(description = "Download a resource from a URL and save it to a local file path.")
    public String downloadResource(
            @ToolParam(description = "The URL to download from") String url,
            @ToolParam(description = "The local file path to save the downloaded resource") String savePath
    ) {
        log.info("Downloading resource from: {} to: {}", url, savePath);

        HttpURLConnection connection = null;
        try {
            URL downloadUrl = new URL(url);
            connection = (HttpURLConnection) downloadUrl.openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(CONNECT_TIMEOUT);
            connection.setReadTimeout(READ_TIMEOUT);
            connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)");

            int responseCode = connection.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                return "Error: HTTP response code " + responseCode + " for URL: " + url;
            }

            Path path = Paths.get(savePath);

            // 自动创建父目录
            Path parent = path.getParent();
            if (parent != null && !Files.exists(parent)) {
                Files.createDirectories(parent);
                log.info("Created parent directories: {}", parent);
            }

            // 下载文件
            try (InputStream inputStream = connection.getInputStream()) {
                long bytesCopied = Files.copy(inputStream, path, StandardCopyOption.REPLACE_EXISTING);
                long fileSizeKB = bytesCopied / 1024;
                return String.format("Download complete. File saved to: %s (Size: %d KB)", savePath, fileSizeKB);
            }
        } catch (Exception e) {
            log.error("Error downloading resource from: {} to: {}", url, savePath, e);
            return "Error downloading resource: " + e.getMessage();
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }
}
