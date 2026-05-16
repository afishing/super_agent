package com.yupi.yuaiagent.agent.controller;

import com.yupi.yuaiagent.agent.core.ReActAgent;
import com.yupi.yuaiagent.agent.model.AgentRequest;
import com.yupi.yuaiagent.agent.model.AgentState;
import com.yupi.yuaiagent.common.model.BaseResponse;
import com.yupi.yuaiagent.common.model.ResultUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.concurrent.ConcurrentHashMap;

/**
 * 智能体 API 控制器
 */
@RestController
@RequestMapping("/api/agent")
@Tag(name = "AI 超级智能体")
@Slf4j
public class AgentController {

    private final ReActAgent reActAgent;

    // 内存缓存已完成的任务状态
    private final ConcurrentHashMap<String, AgentState> taskResults = new ConcurrentHashMap<>();

    public AgentController(ReActAgent reActAgent) {
        this.reActAgent = reActAgent;
    }

    /**
     * 同步执行智能体任务
     */
    @PostMapping("/run")
    @Operation(summary = "同步执行智能体任务")
    public BaseResponse<AgentState> runAgent(@RequestBody AgentRequest request) {
        log.info("Received agent run request with goal: {}", request.getGoal());
        AgentState result = reActAgent.run(request.getGoal());
        taskResults.put(result.getTaskId(), result);
        return ResultUtils.success(result);
    }

    /**
     * SSE 流式执行智能体任务
     */
    @GetMapping(value = "/run/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "SSE 流式执行智能体任务")
    public Flux<ServerSentEvent<String>> runAgentStream(@RequestParam String goal) {
        log.info("Received agent stream request with goal: {}", goal);
        return reActAgent.runStream(goal)
                .map(event -> ServerSentEvent.<String>builder()
                        .data(event)
                        .build());
    }

    /**
     * 查询智能体任务状态
     */
    @GetMapping("/status/{taskId}")
    @Operation(summary = "查询智能体任务状态")
    public BaseResponse<AgentState> getTaskStatus(@PathVariable String taskId) {
        AgentState state = taskResults.get(taskId);
        if (state == null) {
            return ResultUtils.error(404, "Task not found: " + taskId);
        }
        return ResultUtils.success(state);
    }
}
