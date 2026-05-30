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
            @ToolParam(description = "The file path to read") String path
    ) {
        log.info("Reading file: {}", path);

        try {
            Path filePath = Paths.get(path);
            if (!Files.exists(filePath)) {
                return "Error: File does not exist: " + path;
            }
            if (Files.isDirectory(filePath)) {
                return "Error: Path is a directory, not a file: " + path;
            }

            String content = Files.readString(filePath, StandardCharsets.UTF_8);
            return content;
        } catch (Exception e) {
            log.error("Error reading file: {}", path, e);
            return "Error reading file: " + e.getMessage();
        }
    }

    @Tool(description = "Write content to a file at the specified path. Creates the file if it doesn't exist.")
    public String writeFile(
            @ToolParam(description = "The file path to write to") String path,
            @ToolParam(description = "The content to write") String content
    ) {
        log.info("Writing to file: {}", path);

        try {
            Path filePath = Paths.get(path);

            // 自动创建父目录
            Path parent = filePath.getParent();
            if (parent != null && !Files.exists(parent)) {
                Files.createDirectories(parent);
                log.info("Created parent directories: {}", parent);
            }

            Files.writeString(filePath, content, StandardCharsets.UTF_8);
            return "File written successfully: " + path;
        } catch (Exception e) {
            log.error("Error writing file: {}", path, e);
            return "Error writing file: " + e.getMessage();
        }
    }
}
