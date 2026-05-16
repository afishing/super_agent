package com.yupi.yuaiagent.tools;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * 终端命令执行工具
 */
@Slf4j
@Component
public class TerminalTool {

    private static final int TIMEOUT_SECONDS = 30;
    private static final int MAX_OUTPUT_LENGTH = 3000;

    /**
     * 危险命令黑名单模式列表
     */
    private static final List<Pattern> DANGEROUS_PATTERNS = List.of(
            Pattern.compile("(?i)rm\\s+-rf\\s+/"),
            Pattern.compile("(?i)rm\\s+-r\\s+-f\\s+/"),
            Pattern.compile("(?i)del\\s+/s\\s+/[a-zA-Z]:\\\\"),
            Pattern.compile("(?i)format\\s+[a-zA-Z]:"),
            Pattern.compile("(?i)rd\\s+/s\\s+/[a-zA-Z]:\\\\"),
            Pattern.compile("(?i)shutdown"),
            Pattern.compile("(?i):\\(\\)\\s*\\{\\s*:\\)\\s*&\\s*\\}"), // fork bomb
            Pattern.compile("(?i)mkfs"),
            Pattern.compile("(?i)dd\\s+if="),
            Pattern.compile("(?i)>\\s*/dev/sd"),
            Pattern.compile("(?i)cipher\\s+/w")
    );

    @Tool(description = "Execute a command in the system terminal. Use with caution.")
    public String executeCommand(
            @ToolParam(description = "The command to execute") String command
    ) {
        log.info("Executing command: {}", command);

        // 检查危险命令
        if (isDangerousCommand(command)) {
            String warning = "Error: Command rejected for safety reasons. The command contains potentially dangerous operations.";
            log.warn("Rejected dangerous command: {}", command);
            return warning;
        }

        try {
            ProcessBuilder processBuilder;
            String osName = System.getProperty("os.name", "").toLowerCase();

            if (osName.contains("win")) {
                processBuilder = new ProcessBuilder("cmd", "/c", command);
            } else {
                processBuilder = new ProcessBuilder("sh", "-c", command);
            }

            processBuilder.redirectErrorStream(true);
            Process process = processBuilder.start();

            boolean finished = process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS);

            if (!finished) {
                process.destroyForcibly();
                return "Error: Command timed out after " + TIMEOUT_SECONDS + " seconds and was forcibly terminated.";
            }

            String output = readProcessOutput(process);

            int exitCode = process.exitValue();
            String result = output.isEmpty()
                    ? "Command executed with exit code: " + exitCode
                    : output;

            if (result.length() > MAX_OUTPUT_LENGTH) {
                result = result.substring(0, MAX_OUTPUT_LENGTH)
                        + "\n\n[Output truncated at " + MAX_OUTPUT_LENGTH + " characters]";
            }

            return result;
        } catch (Exception e) {
            log.error("Error executing command: {}", command, e);
            return "Error executing command: " + e.getMessage();
        }
    }

    private boolean isDangerousCommand(String command) {
        for (Pattern pattern : DANGEROUS_PATTERNS) {
            if (pattern.matcher(command).find()) {
                return true;
            }
        }
        return false;
    }

    private String readProcessOutput(Process process) throws Exception {
        StringBuilder output = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) {
                output.append(line).append("\n");
            }
        }
        return output.toString().trim();
    }
}
