package cn.net.hbl.ai.translation.controller;

import cn.net.hbl.ai.translation.dto.agent.AgentTaskRequest;
import cn.net.hbl.ai.translation.dto.agent.AgentTaskResponse;
import cn.net.hbl.ai.translation.dto.agent.AgentTaskSummaryResponse;
import cn.net.hbl.ai.translation.dto.agent.AgentToolInfo;
import cn.net.hbl.ai.translation.service.AgentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

/**
 * AI Agent 控制器
 *
 * <p>提供任务执行、历史查询、详情查看、工具清单与 SSE 流式执行接口；
 * 路径位于 {@code /api/agent/**}，自动受 {@code AuthTokenInterceptor} 登录鉴权保护，
 * JSON 响应由 {@code ApiResponseAdvice} 统一包装。
 *
 * @author hbl
 * @version 1.0.0
 */
@Slf4j
@RestController
@RequestMapping("/api/agent")
@RequiredArgsConstructor
@Validated
public class AgentController {

    private final AgentService agentService;

    /**
     * 提交并同步执行一次 Agent 任务
     */
    @PostMapping("/tasks")
    public AgentTaskResponse runTask(@Valid @RequestBody AgentTaskRequest request) {
        log.info("收到 AI Agent 任务请求: messageLength={}", request.getMessage() == null ? 0 : request.getMessage().length());
        return agentService.runTask(request);
    }

    /**
     * 当前用户的历史任务（分页）
     */
    @GetMapping("/tasks")
    public Page<AgentTaskSummaryResponse> listTasks(
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "10") int size) {
        return agentService.listTasks(page, size);
    }

    /**
     * 任务详情（包含步骤时间线）
     */
    @GetMapping("/tasks/{id}")
    public AgentTaskResponse getTask(@PathVariable("id") Long id) {
        return agentService.getTask(id);
    }

    /**
     * 可用工具清单
     */
    @GetMapping("/tools")
    public List<AgentToolInfo> listTools() {
        return agentService.listTools();
    }

    /**
     * SSE 流式执行 Agent 任务：事件 plan / tool_call / tool_result / final / error
     */
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@RequestParam("message") String message,
                             @RequestParam(value = "sessionId", required = false) String sessionId,
                             @RequestParam(value = "sourceLanguage", required = false) String sourceLanguage,
                             @RequestParam(value = "targetLanguage", required = false) String targetLanguage) {
        AgentTaskRequest request = AgentTaskRequest.builder()
                .message(message)
                .sessionId(sessionId)
                .sourceLanguage(sourceLanguage)
                .targetLanguage(targetLanguage)
                .build();
        return agentService.streamTask(request);
    }
}
