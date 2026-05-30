package com.yupi.yuaiagent.agent.core;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yupi.yuaiagent.agent.model.AgentState;
import com.yupi.yuaiagent.agent.model.PlanStep;
import com.yupi.yuaiagent.agent.model.ThoughtRecord;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.FluxSink;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * ReAct 智能体核心实现
 * <p>
 * 实现 ReAct (Reasoning + Acting) 循环：
 * Thought -> Action -> Observation -> ... -> Final Answer
 * <p>
 * 关键设计：手动控制工具调用，不使用 Spring AI 的自动 Function Calling，
 * 而是让 AI 输出结构化文本，手动解析并调用对应工具。
 */
@Component
@Slf4j
public class ReActAgent {

    private final ChatClient chatClient;
    private final ToolCallback[] toolCallbacks;
    private final ObjectMapper objectMapper;

    @Value("${yuai.agent.max-iterations:20}")
    private int maxIterations;

    /**
     * 系统提示词模板
     */
    private static final String REACT_SYSTEM_PROMPT = """
            你是一个使用 ReAct（推理+行动）模式自主完成任务的 AI 智能体。

            你可以使用以下工具：
            %s

            【重要】每一步你都必须严格按以下格式回复，不要加任何多余内容：
            Thought: [你对下一步该怎么做的思考]
            Action: [工具名称，任务完成时填 FINISH]
            Action Input: [工具输入，JSON 格式]

            任务完成时：
            Thought: [总结完成情况]
            Action: FINISH
            Action Input: [最终答案]

            规则：
            1. 每次只输出一组 Thought/Action/Action Input
            2. 需要信息或执行操作时使用工具
            3. 工具失败时尝试其他方法
            4. 格式必须严格：Thought: 后换行，Action: 后换行，Action Input: 后换行
            5. Action Input 必须是合法 JSON
            """;

    /**
     * 规划提示词模板
     */
    private static final String PLAN_PROMPT = """
            You are a planning AI. Break down the following goal into clear, actionable steps.
            Each step should be a single, concrete action that can be executed using available tools.

            Available tools: %s

            Goal: %s

            Please provide the plan as a JSON array of objects, each with "stepNumber" (integer) and "description" (string).
            Example: [{"stepNumber": 1, "description": "Search for information about X"}, ...]
            
            Respond with ONLY the JSON array, no other text.
            """;

    /**
     * 解析 AI 回复中 Thought/Action/Action Input 的正则模式
     */
    private static final Pattern REACT_PATTERN = Pattern.compile(
            "Thought:\\s*(.+?)(?=\\s*Action:)\\s*Action:\\s*(.+?)(?=\\s*Action\\s*Input:)\\s*Action\\s*Input:\\s*(.+)",
            Pattern.DOTALL | Pattern.CASE_INSENSITIVE
    );

    public ReActAgent(ChatClient agentChatClient, ToolCallback[] allToolCallbacks) {
        this.chatClient = agentChatClient;
        this.toolCallbacks = allToolCallbacks;
        this.objectMapper = new ObjectMapper();
    }

    /**
     * 同步执行智能体任务
     *
     * @param userGoal 用户目标
     * @return 智能体最终状态
     */
    public AgentState run(String userGoal) {
        log.info("Starting agent task with goal: {}", userGoal);

        AgentState state = new AgentState();
        state.setUserGoal(userGoal);
        state.setTaskId(UUID.randomUUID().toString());
        state.setHistory(new ArrayList<>());
        state.setMaxIterations(maxIterations);

        // 1. 先规划：让 AI 生成执行计划
        try {
            List<PlanStep> plan = generatePlan(userGoal);
            state.setPlan(plan);
            log.info("Generated plan with {} steps for task: {}", plan.size(), state.getTaskId());
        } catch (Exception e) {
            log.error("Failed to generate plan, will proceed without explicit plan", e);
            state.setPlan(new ArrayList<>());
        }

        // 2. ReAct 循环执行
        for (int i = 0; i < state.getMaxIterations() && !state.isCompleted(); i++) {
            log.info("Iteration {}/{} for task: {}", i + 1, state.getMaxIterations(), state.getTaskId());

            try {
                ThoughtRecord record = executeOneStep(state, i);
                state.getHistory().add(record);

                if ("FINISH".equalsIgnoreCase(record.getAction())) {
                    state.setCompleted(true);
                    state.setFinalAnswer(record.getObservation());
                    log.info("Task completed. Final answer: {}", record.getObservation());
                }
            } catch (Exception e) {
                log.error("Error in iteration {} for task: {}", i, state.getTaskId(), e);
                ThoughtRecord errorRecord = ThoughtRecord.builder()
                        .iteration(i)
                        .thought("Error occurred: " + e.getMessage())
                        .action("ERROR")
                        .actionInput("")
                        .observation("Error: " + e.getMessage())
                        .build();
                state.getHistory().add(errorRecord);
                // 出错不终止，继续尝试
            }
        }

        if (!state.isCompleted()) {
            log.warn("Task did not complete within {} iterations for task: {}",
                    state.getMaxIterations(), state.getTaskId());
            state.setFinalAnswer("Task could not be completed within the maximum number of iterations.");
        }

        return state;
    }

    /**
     * 流式执行智能体任务（SSE）
     *
     * @param userGoal 用户目标
     * @return Flux 流，每个元素是一个 JSON 事件
     */
    public Flux<String> runStream(String userGoal) {
        log.info("Starting streaming agent task with goal: {}", userGoal);

        return Flux.create(sink -> {
            AgentState state = new AgentState();
            state.setUserGoal(userGoal);
            state.setTaskId(UUID.randomUUID().toString());
            state.setHistory(new ArrayList<>());
            state.setMaxIterations(maxIterations);

            // 发送开始事件
            emitEvent(sink, "start", "Task started: " + userGoal);

            // 1. 规划阶段
            try {
                emitEvent(sink, "plan", "Generating execution plan...");
                List<PlanStep> plan = generatePlan(userGoal);
                state.setPlan(plan);

                for (PlanStep step : plan) {
                    emitEvent(sink, "plan", "Step " + step.getStepNumber() + ": " + step.getDescription());
                }
            } catch (Exception e) {
                log.error("Failed to generate plan in stream mode", e);
                state.setPlan(new ArrayList<>());
                emitEvent(sink, "plan", "Plan generation failed, proceeding with direct execution");
            }

            // 2. ReAct 循环
            for (int i = 0; i < state.getMaxIterations() && !state.isCompleted(); i++) {
                log.info("Stream iteration {}/{} for task: {}", i + 1, state.getMaxIterations(), state.getTaskId());

                try {
                    ThoughtRecord record = executeOneStep(state, i);
                    state.getHistory().add(record);

                    // 流式发送每个步骤
                    emitEvent(sink, "thought", record.getThought());
                    emitEvent(sink, "action", record.getAction());

                    if (!"FINISH".equalsIgnoreCase(record.getAction())) {
                        emitEvent(sink, "action_input", record.getActionInput());
                        emitEvent(sink, "observation", record.getObservation());
                    }

                    if ("FINISH".equalsIgnoreCase(record.getAction())) {
                        state.setCompleted(true);
                        state.setFinalAnswer(record.getObservation());
                        emitEvent(sink, "finish", record.getObservation());
                    }
                } catch (Exception e) {
                    log.error("Error in stream iteration {} for task: {}", i, state.getTaskId(), e);
                    emitEvent(sink, "error", "Error in iteration " + (i + 1) + ": " + e.getMessage());
                }
            }

            if (!state.isCompleted()) {
                emitEvent(sink, "finish", "Task could not be completed within the maximum number of iterations.");
            }

            sink.complete();
        });
    }

    /**
     * 生成执行计划
     */
    private List<PlanStep> generatePlan(String userGoal) {
        String toolDescriptions = getToolDescriptions();
        String planPrompt = String.format(PLAN_PROMPT, toolDescriptions, userGoal);

        String response = chatClient.prompt()
                .user(planPrompt)
                .call()
                .content();

        log.debug("Plan generation response: {}", response);

        return parsePlanResponse(response);
    }

    /**
     * 执行一步 ReAct 循环
     */
    private ThoughtRecord executeOneStep(AgentState state, int iteration) {
        // 构建包含历史记录的 prompt
        String userMessage = buildReActPrompt(state);

        // 调用 ChatClient 获取 AI 回复（不传工具，让 AI 输出结构化文本）
        String response = chatClient.prompt()
                .system(String.format(REACT_SYSTEM_PROMPT, getToolDescriptions()))
                .user(userMessage)
                .call()
                .content();

        log.debug("AI response in iteration {}: {}", iteration, response);

        // 解析回复中的 Thought/Action/Action Input
        ThoughtRecord record = parseReActResponse(response, iteration);

        // 如果 Action 不是 FINISH，调用对应工具获取 Observation
        if (!"FINISH".equalsIgnoreCase(record.getAction()) && !"ERROR".equalsIgnoreCase(record.getAction())) {
            String observation = executeTool(record.getAction(), record.getActionInput());
            record.setObservation(observation);
            log.info("Tool {} returned observation: {}", record.getAction(),
                    observation.length() > 200 ? observation.substring(0, 200) + "..." : observation);
        } else if ("FINISH".equalsIgnoreCase(record.getAction())) {
            // FINISH 时，Action Input 就是最终答案
            record.setObservation(record.getActionInput());
        }

        return record;
    }

    /**
     * 构建 ReAct prompt，包含历史记录
     */
    private String buildReActPrompt(AgentState state) {
        StringBuilder sb = new StringBuilder();
        sb.append("Goal: ").append(state.getUserGoal()).append("\n\n");

        // 添加计划信息
        if (state.getPlan() != null && !state.getPlan().isEmpty()) {
            sb.append("Plan:\n");
            for (PlanStep step : state.getPlan()) {
                sb.append("  Step ").append(step.getStepNumber()).append(": ")
                        .append(step.getDescription())
                        .append(" [").append(step.getStatus()).append("]\n");
            }
            sb.append("\n");
        }

        // 添加历史记录
        if (state.getHistory() != null && !state.getHistory().isEmpty()) {
            sb.append("Previous steps:\n");
            for (ThoughtRecord record : state.getHistory()) {
                sb.append("Iteration ").append(record.getIteration()).append(":\n");
                sb.append("  Thought: ").append(record.getThought()).append("\n");
                sb.append("  Action: ").append(record.getAction()).append("\n");
                sb.append("  Action Input: ").append(record.getActionInput()).append("\n");
                sb.append("  Observation: ").append(record.getObservation()).append("\n\n");
            }
        }

        sb.append("What should I do next? Respond with Thought, Action, and Action Input.");

        return sb.toString();
    }

    /**
     * 解析 AI 的 ReAct 格式回复
     */
    private ThoughtRecord parseReActResponse(String response, int iteration) {
        Matcher matcher = REACT_PATTERN.matcher(response.trim());

        if (matcher.find()) {
            String thought = matcher.group(1).trim();
            String action = matcher.group(2).trim();
            String actionInput = matcher.group(3).trim();

            return ThoughtRecord.builder()
                    .iteration(iteration)
                    .thought(thought)
                    .action(action)
                    .actionInput(actionInput)
                    .observation("") // 将在执行工具后填充
                    .build();
        }

        // 如果无法解析标准格式，尝试更宽松的匹配
        log.warn("Could not parse ReAct response in standard format, attempting fallback parse");
        return parseFallback(response, iteration);
    }

    /**
     * 宽松的回退解析
     */
    private ThoughtRecord parseFallback(String response, int iteration) {
        String thought = "";
        String action = "FINISH";
        String actionInput = response;

        // 尝试提取 Thought
        int thoughtIdx = response.indexOf("Thought:");
        if (thoughtIdx != -1) {
            int actionIdx = response.indexOf("Action:", thoughtIdx);
            if (actionIdx != -1) {
                thought = response.substring(thoughtIdx + 8, actionIdx).trim();
            }
        }

        // 尝试提取 Action
        int actionIdx = response.indexOf("Action:");
        if (actionIdx != -1) {
            int actionInputIdx = response.indexOf("Action Input:", actionIdx);
            if (actionInputIdx != -1) {
                action = response.substring(actionIdx + 7, actionInputIdx).trim();
                actionInput = response.substring(actionInputIdx + 13).trim();
            }
        }

        return ThoughtRecord.builder()
                .iteration(iteration)
                .thought(thought.isEmpty() ? "Processing response" : thought)
                .action(action)
                .actionInput(actionInput)
                .observation("")
                .build();
    }

    /**
     * 执行工具调用
     *
     * @param toolName  工具名称
     * @param toolInput 工具输入（JSON 字符串）
     * @return 工具执行结果
     */
    private String executeTool(String toolName, String toolInput) {
        log.info("Executing tool: {} with input: {}", toolName, toolInput);

        try {
            for (ToolCallback callback : toolCallbacks) {
                if (callback.getToolDefinition().name().equals(toolName)) {
                    String result;
                    try {
                        result = callback.call(toolInput);
                    } catch (Exception parseEx) {
                        // AI 输出的 JSON 可能不规范（中文未转义、换行等），尝试修复
                        log.warn("Direct call failed, attempting JSON repair for tool: {}", toolName);
                        String repairedInput = repairJson(toolInput);
                        result = callback.call(repairedInput);
                    }
                    log.debug("Tool {} result: {}", toolName,
                            result != null && result.length() > 200
                                    ? result.substring(0, 200) + "..." : result);
                    return result != null ? result : "Tool returned null result.";
                }
            }
            String errorMsg = "Error: Tool '" + toolName + "' not found. Available tools: " + getToolNames();
            log.warn(errorMsg);
            return errorMsg;
        } catch (Exception e) {
            log.error("Error executing tool: {}", toolName, e);
            return "Error executing tool '" + toolName + "': " + e.getMessage();
        }
    }

    /**
     * 修复 AI 输出的不规范 JSON：转义特殊字符、处理未闭合引号等
     */
    private String repairJson(String json) {
        if (json == null || json.isBlank()) return "{}";
        json = json.trim();

        // 如果已经是合法 JSON，直接返回
        try {
            objectMapper.readTree(json);
            return json;
        } catch (Exception ignored) {}

        // 尝试提取 JSON 对象 {...}
        int start = json.indexOf('{');
        int end = json.lastIndexOf('}');
        if (start >= 0 && end > start) {
            String inner = json.substring(start, end + 1);
            // 逐字符修复：确保字符串值内的特殊字符被转义
            StringBuilder sb = new StringBuilder();
            boolean inString = false;
            char prev = 0;
            for (int i = 0; i < inner.length(); i++) {
                char c = inner.charAt(i);
                if (c == '"' && prev != '\\') {
                    inString = !inString;
                    sb.append(c);
                } else if (inString) {
                    // 在字符串内部，转义换行和回车
                    if (c == '\n') sb.append("\\n");
                    else if (c == '\r') sb.append("");
                    else if (c == '\t') sb.append("\\t");
                    else sb.append(c);
                } else {
                    sb.append(c);
                }
                prev = c;
            }

            String repaired = sb.toString();
            try {
                objectMapper.readTree(repaired);
                return repaired;
            } catch (Exception ignored) {}
        }

        // 最后兜底：把整个字符串作为一个 value 包裹
        try {
            return "{\"raw_input\": " + objectMapper.writeValueAsString(json) + "}";
        } catch (Exception e) {
            return "{}";
        }
    }

    /**
     * 获取所有工具的描述信息
     */
    private String getToolDescriptions() {
        StringBuilder sb = new StringBuilder();
        for (ToolCallback callback : toolCallbacks) {
            sb.append("- ").append(callback.getToolDefinition().name())
                    .append(": ").append(callback.getToolDefinition().description())
                    .append("\n");
        }
        return sb.toString().trim();
    }

    /**
     * 获取所有工具名称列表
     */
    private String getToolNames() {
        StringBuilder sb = new StringBuilder();
        for (ToolCallback callback : toolCallbacks) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(callback.getToolDefinition().name());
        }
        return sb.toString();
    }

    /**
     * 解析规划响应为 List<PlanStep>
     */
    private List<PlanStep> parsePlanResponse(String response) {
        List<PlanStep> steps = new ArrayList<>();

        try {
            // 提取 JSON 数组部分（可能包含 markdown 代码块）
            String json = response.trim();
            if (json.contains("```json")) {
                json = json.substring(json.indexOf("["), json.lastIndexOf("]") + 1);
            } else if (json.contains("```")) {
                json = json.substring(json.indexOf("["), json.lastIndexOf("]") + 1);
            } else if (json.contains("[")) {
                json = json.substring(json.indexOf("["), json.lastIndexOf("]") + 1);
            }

            JsonNode arrayNode = objectMapper.readTree(json);
            if (arrayNode.isArray()) {
                for (JsonNode node : arrayNode) {
                    PlanStep step = new PlanStep();
                    step.setStepNumber(node.has("stepNumber") ? node.get("stepNumber").asInt() : steps.size() + 1);
                    step.setDescription(node.has("description") ? node.get("description").asText() : "");
                    step.setStatus("PENDING");
                    steps.add(step);
                }
            }
        } catch (Exception e) {
            log.error("Failed to parse plan response: {}", response, e);
            // 如果解析失败，创建一个默认的单步计划
            steps.add(new PlanStep(1, "Execute the user's goal directly", "PENDING"));
        }

        return steps;
    }

    /**
     * 发送 SSE 事件
     */
    private void emitEvent(FluxSink<String> sink, String type, String content) {
        try {
            String json = objectMapper.writeValueAsString(
                    new SseEvent(type, content)
            );
            sink.next(json);
        } catch (Exception e) {
            log.error("Failed to emit SSE event", e);
            sink.next("{\"type\":\"error\",\"content\":\"Failed to serialize event\"}");
        }
    }

    /**
     * SSE 事件内部模型
     */
    private record SseEvent(String type, String content) {
    }
}
