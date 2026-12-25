package cn.net.hbl.ai.translation.service.impl;

import cn.net.hbl.ai.translation.dto.agent.AgentStepResponse;
import cn.net.hbl.ai.translation.dto.agent.AgentTaskRequest;
import cn.net.hbl.ai.translation.dto.agent.AgentTaskResponse;
import cn.net.hbl.ai.translation.dto.agent.AgentTaskSummaryResponse;
import cn.net.hbl.ai.translation.dto.agent.AgentToolInfo;
import cn.net.hbl.ai.translation.entity.AgentStep;
import cn.net.hbl.ai.translation.entity.AgentTask;
import cn.net.hbl.ai.translation.enums.AgentTaskStatusEnum;
import cn.net.hbl.ai.translation.repository.AgentStepRepository;
import cn.net.hbl.ai.translation.repository.AgentTaskRepository;
import cn.net.hbl.ai.translation.security.UserContext;
import cn.net.hbl.ai.translation.service.AgentService;
import cn.net.hbl.ai.translation.service.agent.AgentContext;
import cn.net.hbl.ai.translation.service.agent.AgentEventListener;
import cn.net.hbl.ai.translation.service.agent.AgentOrchestrator;
import cn.net.hbl.ai.translation.service.agent.tool.AgentTool;
import cn.net.hbl.ai.translation.service.agent.tool.AgentToolRegistry;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executor;

/**
 * AI Agent 服务实现
 *
 * <p>负责用户上下文解析、任务创建与归属校验、调用编排器执行任务、
 * 输出 DTO 映射以及 SSE 流式事件封装。
 *
 * @author hbl
 * @version 1.0.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentServiceImpl implements AgentService {

    private static final long SSE_TIMEOUT_MS = 120_000L;
    private static final int DEFAULT_MAX_LIST_SIZE = 50;

    private final AgentOrchestrator agentOrchestrator;
    private final AgentTaskRepository agentTaskRepository;
    private final AgentStepRepository agentStepRepository;
    private final AgentToolRegistry toolRegistry;
    private final ObjectMapper objectMapper;
    private final Executor chatSseExecutor;

    @Override
    public AgentTaskResponse runTask(AgentTaskRequest request) {
        Long userId = requireUserId();
        String message = validateMessage(request);
        String sessionId = resolveSessionId(request);
        AgentTask task = createTask(userId, sessionId, message);
        AgentContext ctx = buildContext(userId, sessionId, task.getId(), request);

        AgentTask executed = agentOrchestrator.execute(task, ctx, message, AgentEventListener.NOOP);
        if (executed == null) {
            executed = task;
        }
        List<AgentStep> steps = agentStepRepository.findByTaskIdOrderByStepOrderAsc(executed.getId());
        return toResponse(executed, steps);
    }

    @Override
    public SseEmitter streamTask(AgentTaskRequest request) {
        Long userId = requireUserId();
        String message = validateMessage(request);
        String sessionId = resolveSessionId(request);
        AgentTask task = createTask(userId, sessionId, message);
        AgentContext ctx = buildContext(userId, sessionId, task.getId(), request);

        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        Long taskId = task.getId();
        AgentEventListener listener = new SseAgentEventListener(emitter, objectMapper, taskId);

        emitter.onTimeout(() -> {
            try {
                sendSse(emitter, "error", Map.of("message", "SSE 连接超时"));
            } catch (Exception ignore) {
            }
            try {
                emitter.complete();
            } catch (RuntimeException ignore) {
            }
        });
        emitter.onError(ex -> log.warn("Agent SSE 连接错误: taskId={}, err={}", taskId, ex.getMessage()));

        try {
            chatSseExecutor.execute(() -> {
                try {
                    agentOrchestrator.execute(task, ctx, message, listener);
                    try {
                        emitter.complete();
                    } catch (Exception ignore) {
                    }
                } catch (Exception e) {
                    log.warn("Agent SSE 任务执行异常: taskId={}, err={}", taskId, e.getMessage());
                    try {
                        sendSse(emitter, "error", Map.of("message", "任务执行失败: " + safeMessage(e)));
                    } catch (Exception ignore) {
                    }
                    try {
                        emitter.complete();
                    } catch (Exception ignore) {
                    }
                }
            });
        } catch (Exception e) {
            log.error("提交 Agent SSE 任务失败: taskId={}, err={}", taskId, e.getMessage());
            throw new IllegalStateException("系统繁忙，请稍后重试");
        }
        return emitter;
    }

    @Override
    public AgentTaskResponse getTask(Long id) {
        Long userId = requireUserId();
        AgentTask task = agentTaskRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new IllegalArgumentException("任务不存在"));
        List<AgentStep> steps = agentStepRepository.findByTaskIdOrderByStepOrderAsc(task.getId());
        return toResponse(task, steps);
    }

    @Override
    public Page<AgentTaskSummaryResponse> listTasks(int page, int size) {
        Long userId = requireUserId();
        int safePage = Math.max(0, page);
        int safeSize = size <= 0 ? 10 : Math.min(size, DEFAULT_MAX_LIST_SIZE);
        Pageable pageable = PageRequest.of(safePage, safeSize);
        return agentTaskRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable)
                .map(this::toSummary);
    }

    @Override
    public List<AgentToolInfo> listTools() {
        List<AgentToolInfo> result = new ArrayList<>();
        for (AgentTool tool : toolRegistry.list()) {
            result.add(AgentToolInfo.builder()
                    .name(tool.name())
                    .description(tool.description())
                    .parameters(tool.inputSchema())
                    .build());
        }
        return result;
    }

    // ==================== 内部辅助 ====================

    private Long requireUserId() {
        Long userId = UserContext.getUserId();
        if (userId == null) {
            throw new IllegalStateException("未登录");
        }
        return userId;
    }

    private String validateMessage(AgentTaskRequest request) {
        if (request == null || !StringUtils.hasText(request.getMessage())) {
            throw new IllegalArgumentException("消息内容不能为空");
        }
        String message = request.getMessage().trim();
        if (message.length() > 4000) {
            throw new IllegalArgumentException("消息长度不能超过4000字符");
        }
        return message;
    }

    private String resolveSessionId(AgentTaskRequest request) {
        if (request != null && StringUtils.hasText(request.getSessionId())) {
            return request.getSessionId().trim();
        }
        return UUID.randomUUID().toString();
    }

    private AgentTask createTask(Long userId, String sessionId, String message) {
        AgentTask task = AgentTask.builder()
                .sessionId(sessionId)
                .userId(userId)
                .title(buildTitle(message))
                .prompt(message)
                .status(AgentTaskStatusEnum.RUNNING)
                .stepsCount(0)
                .fallback(false)
                .totalTokens(0)
                .build();
        return agentTaskRepository.save(task);
    }

    private AgentContext buildContext(Long userId, String sessionId, Long taskId, AgentTaskRequest request) {
        return AgentContext.builder()
                .userId(userId)
                .sessionId(sessionId)
                .taskId(taskId)
                .sourceLanguage(request.getSourceLanguage())
                .targetLanguage(request.getTargetLanguage())
                .build();
    }

    private String buildTitle(String message) {
        String singleLine = message.replaceAll("\\s+", " ").trim();
        return singleLine.length() <= 60 ? singleLine : singleLine.substring(0, 60) + "...";
    }

    private AgentTaskResponse toResponse(AgentTask task, List<AgentStep> steps) {
        List<AgentStepResponse> stepResponses = new ArrayList<>();
        if (steps != null) {
            for (AgentStep step : steps) {
                stepResponses.add(AgentStepResponse.builder()
                        .id(step.getId())
                        .stepOrder(step.getStepOrder())
                        .stepType(step.getStepType() == null ? null : step.getStepType().name())
                        .toolName(step.getToolName())
                        .toolInput(step.getToolInput())
                        .toolOutput(step.getToolOutput())
                        .content(step.getContent())
                        .status(step.getStatus() == null ? null : step.getStatus().name())
                        .durationMs(step.getDurationMs())
                        .createdAt(step.getCreatedAt())
                        .build());
            }
        }
        return AgentTaskResponse.builder()
                .id(task.getId())
                .sessionId(task.getSessionId())
                .title(task.getTitle())
                .prompt(task.getPrompt())
                .status(task.getStatus() == null ? null : task.getStatus().name())
                .planSummary(task.getPlanSummary())
                .finalAnswer(task.getFinalAnswer())
                .stepsCount(task.getStepsCount())
                .usedTools(task.getUsedTools())
                .model(task.getModel())
                .fallback(task.getFallback())
                .totalTokens(task.getTotalTokens())
                .durationMs(task.getDurationMs())
                .errorMessage(task.getErrorMessage())
                .createdAt(task.getCreatedAt())
                .completedAt(task.getCompletedAt())
                .steps(stepResponses)
                .build();
    }

    private AgentTaskSummaryResponse toSummary(AgentTask task) {
        return AgentTaskSummaryResponse.builder()
                .id(task.getId())
                .sessionId(task.getSessionId())
                .title(task.getTitle())
                .prompt(task.getPrompt())
                .status(task.getStatus() == null ? null : task.getStatus().name())
                .finalAnswer(truncate(task.getFinalAnswer(), 120))
                .stepsCount(task.getStepsCount())
                .usedTools(task.getUsedTools())
                .model(task.getModel())
                .fallback(task.getFallback())
                .durationMs(task.getDurationMs())
                .createdAt(task.getCreatedAt())
                .completedAt(task.getCompletedAt())
                .build();
    }

    private String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }

    private String safeMessage(Throwable e) {
        if (e == null) {
            return "未知错误";
        }
        return StringUtils.hasText(e.getMessage()) ? e.getMessage() : e.getClass().getSimpleName();
    }

    private void sendSse(SseEmitter emitter, String eventName, Object payload) {
        try {
            String json = payload instanceof String s ? s : objectMapper.writeValueAsString(payload);
            emitter.send(SseEmitter.event().name(eventName).data(json));
        } catch (Exception e) {
            log.debug("发送 Agent SSE 事件失败[event={}]: {}", eventName, e.getMessage());
        }
    }

    /**
     * 把编排器事件转换为 SSE 事件
     */
    private class SseAgentEventListener implements AgentEventListener {
        private final SseEmitter emitter;
        private final ObjectMapper mapper;
        private final Long taskId;

        SseAgentEventListener(SseEmitter emitter, ObjectMapper mapper, Long taskId) {
            this.emitter = emitter;
            this.mapper = mapper;
            this.taskId = taskId;
        }

        private void emit(String eventName, Map<String, Object> payload) {
            try {
                Map<String, Object> data = new LinkedHashMap<>(payload);
                data.putIfAbsent("taskId", taskId);
                emitter.send(SseEmitter.event().name(eventName).data(mapper.writeValueAsString(data)));
            } catch (Exception e) {
                log.debug("发送 Agent SSE 事件失败[event={}, taskId={}]: {}", eventName, taskId, e.getMessage());
            }
        }

        @Override
        public void onPlan(String summary) {
            emit("plan", Map.of("summary", summary == null ? "" : summary));
        }

        @Override
        public void onToolCall(String toolName, String inputJson) {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("tool", toolName);
            payload.put("input", inputJson);
            emit("tool_call", payload);
        }

        @Override
        public void onToolResult(String toolName, String outputJson, boolean success, long durationMs) {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("tool", toolName);
            payload.put("output", outputJson);
            payload.put("success", success);
            payload.put("durationMs", durationMs);
            emit("tool_result", payload);
        }

        @Override
        public void onFinal(String answer) {
            emit("final", Map.of("answer", answer == null ? "" : answer));
        }

        @Override
        public void onError(String message) {
            emit("error", Map.of("message", message == null ? "" : message));
        }
    }
}
