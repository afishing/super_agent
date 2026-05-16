package com.yupi.yuaiagent.tools;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 文件操作工具，支持读写文件
 */
@Slf4j
@Component
public class FileOperationTool {

    @Tool(description = "Read content from a file at the specified path.")
    public String readFile(
            @ToolParam(description = "The file path to read") String filePath
    ) {
        log.info("Reading file: {}", filePath);

        try {
            Path path = Paths.get(filePath);
            if (!Files.exists(path)) {
                return "Error: File does not exist: " + filePath;
            }
            if (Files.isDirectory(path)) {
                return "Error: Path is a directory, not a file: " + filePath;
            }

            String content = Files.readString(path, StandardCharsets.UTF_8);
            return content;
        } catch (Exception e) {
            log.error("Error reading file: {}", filePath, e);
            return "Error reading file: " + e.getMessage();
        }
    }

    @Tool(description = "Write content to a file at the specified path. Creates the file if it doesn't exist.")
    public String writeFile(
            @ToolParam(description = "The file path to write to") String filePath,
            @ToolParam(description = "The content to write") String content
    ) {
        log.info("Writing to file: {}", filePath);

        try {
            Path path = Paths.get(filePath);

            // 自动创建父目录
            Path parent = path.getParent();
            if (parent != null && !Files.exists(parent)) {
                Files.createDirectories(parent);
                log.info("Created parent directories: {}", parent);
            }

            Files.writeString(path, content, StandardCharsets.UTF_8);
            return "File written successfully: " + filePath;
        } catch (Exception e) {
            log.error("Error writing file: {}", filePath, e);
            return "Error writing file: " + e.getMessage();
        }
    }
}
