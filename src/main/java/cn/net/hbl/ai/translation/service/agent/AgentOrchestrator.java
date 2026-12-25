package cn.net.hbl.ai.translation.service.agent;

import cn.net.hbl.ai.translation.config.AgentProperties;
import cn.net.hbl.ai.translation.config.DashscopeProperties;
import cn.net.hbl.ai.translation.entity.AgentStep;
import cn.net.hbl.ai.translation.entity.AgentTask;
import cn.net.hbl.ai.translation.enums.AgentStepStatusEnum;
import cn.net.hbl.ai.translation.enums.AgentStepTypeEnum;
import cn.net.hbl.ai.translation.enums.AgentTaskStatusEnum;
import cn.net.hbl.ai.translation.repository.AgentStepRepository;
import cn.net.hbl.ai.translation.repository.AgentTaskRepository;
import cn.net.hbl.ai.translation.service.agent.llm.AgentLlmException;
import cn.net.hbl.ai.translation.service.agent.llm.ChatMessage;
import cn.net.hbl.ai.translation.service.agent.llm.ChatResult;
import cn.net.hbl.ai.translation.service.agent.llm.DashscopeChatClient;
import cn.net.hbl.ai.translation.service.agent.llm.ToolCall;
import cn.net.hbl.ai.translation.service.agent.tool.AgentTool;
import cn.net.hbl.ai.translation.service.agent.tool.AgentToolRegistry;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * AI Agent 编排器
 *
 * <p>核心执行循环：构建系统提示与多轮历史 → 调用大模型（function calling）→ 解析工具调用 →
 * 执行工具并记录步骤/观察结果 → 回填模型继续推理 → 收敛为最终答复。
 *
 * <p>降级策略：
 * <ul>
 *     <li>未配置 DashScope API Key：直接使用 {@link RuleBasedPlanner} 规则规划并执行工具；</li>
 *     <li>模型调用异常：若尚无工具结果则切换规则降级；若已有工具结果则基于真实结果汇总答复；</li>
 *     <li>模型在最大步数内未收敛：任务标记 FAILED，避免死循环；</li>
 *     <li>单个工具异常只影响该步骤，错误作为观察结果回填给模型继续推理。</li>
 * </ul>
 *
 * @author hbl
 * @version 1.0.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AgentOrchestrator {

    private static final int DEFAULT_MAX_STEPS = 6;
    private static final int DEFAULT_MAX_CHARS = 4000;
    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("^\\{\\{\\s*([A-Za-z0-9_]+)\\.([A-Za-z0-9_]+)\\s*}}$");

    private final DashscopeChatClient chatClient;
    private final AgentToolRegistry toolRegistry;
    private final RuleBasedPlanner ruleBasedPlanner;
    private final AgentTaskRepository taskRepository;
    private final AgentStepRepository stepRepository;
    private final ObjectMapper objectMapper;
    private final AgentProperties agentProperties;
    private final DashscopeProperties dashscopeProperties;

    /**
     * 执行一次 Agent 任务
     *
     * @param task    已保存的任务（需有 id）
     * @param ctx     执行上下文
     * @param message 用户原始指令
     * @param listener 事件监听（可为 null）
     * @return 回填并保存后的任务
     */
    public AgentTask execute(AgentTask task, AgentContext ctx, String message, AgentEventListener listener) {
        long start = System.currentTimeMillis();
        AgentEventListener l = listener == null ? AgentEventListener.NOOP : listener;
        RunState state = new RunState(task.getId(), l);
        String finalAnswer = null;

        try {
            if (!chatClient.isConfigured()) {
                state.fallback = true;
                state.errorMessage = "DashScope API Key 未配置，已使用规则降级";
                appendPlanSummary(state, "规则降级（未配置模型）");
                String notice = "未配置 DASHSCOPE_API_KEY，已切换规则降级规划";
                saveStep(state, AgentStepTypeEnum.PLAN, null, null, null, notice, AgentStepStatusEnum.SUCCESS, null);
                l.onPlan(notice);
                finalAnswer = runRuleBased(ctx, message, state);
            } else {
                try {
                    finalAnswer = runLlmLoop(task, ctx, message, state);
                } catch (AgentLlmException e) {
                    log.warn("Agent 大模型调用失败，尝试降级: taskId={}, err={}", task.getId(), e.getMessage());
                    state.fallback = true;
                    state.errorMessage = e.getMessage();
                    saveStep(state, AgentStepTypeEnum.ERROR, null, null, null,
                            "模型调用失败：" + e.getMessage() + "，切换规则降级", AgentStepStatusEnum.FAILED, null);
                    l.onError("模型调用失败：" + e.getMessage() + "，切换规则降级");
                    if (state.observations.isEmpty()) {
                        finalAnswer = runRuleBased(ctx, message, state);
                    } else {
                        finalAnswer = buildObservationSummary(state, "大模型调用中断，以下为已执行工具的真实结果汇总：");
                    }
                }
            }

            if (!StringUtils.hasText(finalAnswer)) {
                finalAnswer = "（未生成有效答复）";
            }
            saveStep(state, AgentStepTypeEnum.FINAL, null, null, null, finalAnswer, AgentStepStatusEnum.SUCCESS, null);
            l.onFinal(finalAnswer);
            task.setStatus(AgentTaskStatusEnum.COMPLETED);
            task.setFinalAnswer(finalAnswer);
        } catch (Exception e) {
            log.error("Agent 任务执行失败: taskId={}", task.getId(), e);
            String err = safeMessage(e);
            state.errorMessage = err;
            String failMessage = "任务执行失败：" + err;
            saveStep(state, AgentStepTypeEnum.ERROR, null, null, null, failMessage, AgentStepStatusEnum.FAILED, null);
            l.onError(failMessage);
            task.setStatus(AgentTaskStatusEnum.FAILED);
            task.setFinalAnswer(failMessage);
            if (!StringUtils.hasText(state.planSummary)) {
                state.planSummary = "执行失败";
            }
        }

        task.setPlanSummary(state.planSummary);
        task.setStepsCount(state.stepOrder);
        task.setUsedTools(state.usedTools.isEmpty() ? null : String.join(",", state.usedTools));
        task.setFallback(state.fallback);
        task.setTotalTokens(state.totalTokens);
        task.setModel(dashscopeProperties.resolveAgentModel());
        task.setDurationMs(System.currentTimeMillis() - start);
        task.setCompletedAt(LocalDateTime.now());
        task.setErrorMessage(state.errorMessage);
        return taskRepository.save(task);
    }

    // ==================== LLM 循环路径 ====================

    private String runLlmLoop(AgentTask task, AgentContext ctx, String message, RunState state) {
        state.messages.addAll(buildInitialMessages(task, message));
        int maxSteps = agentProperties.getMaxSteps() > 0 ? agentProperties.getMaxSteps() : DEFAULT_MAX_STEPS;
        List<Map<String, Object>> tools = toolRegistry.toOpenAiTools();

        for (int i = 0; i < maxSteps; i++) {
            ChatResult result = chatClient.chat(state.messages, tools);
            state.totalTokens += result.getPromptTokens() + result.getCompletionTokens();
            List<ToolCall> toolCalls = result.getToolCalls();

            if (toolCalls == null || toolCalls.isEmpty()) {
                String content = result.getContent();
                if (!StringUtils.hasText(content)) {
                    throw new AgentLlmException("模型返回了空答复");
                }
                return content.trim();
            }

            String names = toolCalls.stream().map(ToolCall::getName).filter(Objects::nonNull)
                    .collect(Collectors.joining(", "));
            appendPlanSummary(state, names);
            String planText = "模型决策：调用工具 [" + names + "]"
                    + (StringUtils.hasText(result.getContent()) ? "；说明：" + truncate(result.getContent().trim(), 300) : "");
            saveStep(state, AgentStepTypeEnum.PLAN, null, null, null, planText, AgentStepStatusEnum.SUCCESS, null);
            state.listener.onPlan(planText);

            state.messages.add(ChatMessage.assistant(result.getContent(), toolCalls));

            for (ToolCall tc : toolCalls) {
                String name = tc.getName();
                String rawArgs = tc.getArguments() == null ? "{}" : tc.getArguments();
                Map<String, Object> args;
                try {
                    args = parseArguments(rawArgs);
                } catch (Exception e) {
                    String errJson = toJson(Map.of("error", "工具参数不是合法 JSON: " + safeMessage(e)));
                    saveStep(state, AgentStepTypeEnum.TOOL_CALL, name, truncate(rawArgs, maxChars()), null, null,
                            AgentStepStatusEnum.FAILED, null);
                    state.listener.onToolCall(name, truncate(rawArgs, maxChars()));
                    saveStep(state, AgentStepTypeEnum.TOOL_RESULT, name, null, errJson, null,
                            AgentStepStatusEnum.FAILED, 0L);
                    state.listener.onToolResult(name, errJson, false, 0L);
                    state.messages.add(ChatMessage.tool(tc.getId(), errJson));
                    continue;
                }

                String inputJson = toJson(args);
                saveStep(state, AgentStepTypeEnum.TOOL_CALL, name, truncate(inputJson, maxChars()), null, null,
                        AgentStepStatusEnum.SUCCESS, null);
                state.listener.onToolCall(name, inputJson);

                long t0 = System.currentTimeMillis();
                boolean ok = true;
                String resultJson;
                try {
                    Map<String, Object> output = executeTool(state, ctx, name, args);
                    resultJson = toJson(output);
                } catch (Exception e) {
                    ok = false;
                    resultJson = toJson(Map.of("error", safeMessage(e)));
                }
                long elapsed = System.currentTimeMillis() - t0;
                String stored = truncate(resultJson, maxChars());
                saveStep(state, AgentStepTypeEnum.TOOL_RESULT, name, null, stored, null,
                        ok ? AgentStepStatusEnum.SUCCESS : AgentStepStatusEnum.FAILED, elapsed);
                state.listener.onToolResult(name, stored, ok, elapsed);
                state.messages.add(ChatMessage.tool(tc.getId(), stored));
            }
        }
        throw new MaxStepsExceededException("超过最大推理步数（" + maxSteps + "）");
    }

    private List<ChatMessage> buildInitialMessages(AgentTask task, String message) {
        List<ChatMessage> messages = new ArrayList<>();
        messages.add(ChatMessage.system(buildSystemPrompt()));

        int window = agentProperties.getHistoryWindow();
        if (window > 0 && task != null && StringUtils.hasText(task.getSessionId()) && task.getUserId() != null) {
            try {
                List<AgentTask> history = taskRepository.findByUserIdAndSessionIdAndStatusOrderByCreatedAtDesc(
                        task.getUserId(), task.getSessionId(), AgentTaskStatusEnum.COMPLETED, PageRequest.of(0, window));
                if (history != null && !history.isEmpty()) {
                    List<AgentTask> ordered = new ArrayList<>(history);
                    Collections.reverse(ordered);
                    for (AgentTask h : ordered) {
                        if (h == null || (task.getId() != null && task.getId().equals(h.getId()))) {
                            continue;
                        }
                        if (StringUtils.hasText(h.getPrompt())) {
                            messages.add(ChatMessage.user(truncate(h.getPrompt(), 500)));
                        }
                        if (StringUtils.hasText(h.getFinalAnswer())) {
                            messages.add(ChatMessage.assistant(truncate(h.getFinalAnswer(), 800), null));
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("加载 Agent 会话历史失败，忽略历史继续执行: {}", e.getMessage());
            }
        }
        messages.add(ChatMessage.user(message));
        return messages;
    }

    private String buildSystemPrompt() {
        StringBuilder tools = new StringBuilder();
        for (AgentTool tool : toolRegistry.list()) {
            tools.append("- ").append(tool.name()).append("：").append(tool.description()).append("\n");
        }
        return "你是「智能翻译助手」平台的 AI Agent（智能体），负责理解用户意图、规划并调用工具完成多语言任务。\n"
                + "可用工具：\n" + tools + "\n"
                + "工作规则：\n"
                + "1. 翻译、语言检测、术语检索/新增、质量评估、译后润色、点数查询等事实性结果必须通过调用工具获得，禁止凭空编造或自行翻译。\n"
                + "2. 复杂任务可分多步调用工具：例如先调用 translate_text 得到译文，再调用 assess_quality 评估质量，必要时调用 polish_text 润色。\n"
                + "3. 每次工具返回后，基于真实结果继续推理；所有必要步骤完成后，用简洁中文纯文本给出最终答复（包含译文、质量评分、术语/润色要点等关键信息），不要使用 Markdown 表格、加粗、标题、代码块等格式符号。\n"
                + "4. 工具返回错误时，向用户说明原因并给出可行建议，不要重复无效调用。\n"
                + "5. 只输出与用户任务相关的最终答复，不要输出无关内容。";
    }

    // ==================== 规则降级路径 ====================

    private String runRuleBased(AgentContext ctx, String message, RunState state) {
        AgentPlan plan = ruleBasedPlanner.plan(ctx, message);
        if (plan == null || plan.getCalls() == null || plan.getCalls().isEmpty()) {
            return "无法理解该指令，请尝试：把“待翻译文本”翻译成英文并评估质量。";
        }
        String summary = StringUtils.hasText(plan.getSummary()) ? plan.getSummary()
                : plan.getCalls().stream().map(PlannedToolCall::getName).collect(Collectors.joining(" -> "));
        if (!StringUtils.hasText(state.planSummary)) {
            state.planSummary = "规则降级：" + summary;
        }
        String planText = "规则降级规划：" + summary;
        saveStep(state, AgentStepTypeEnum.PLAN, null, null, null, planText, AgentStepStatusEnum.SUCCESS, null);
        state.listener.onPlan(planText);

        for (PlannedToolCall call : plan.getCalls()) {
            String name = call.getName();
            Map<String, Object> args = resolvePlaceholders(call.getArguments(), state.observations);
            String inputJson = toJson(args);
            saveStep(state, AgentStepTypeEnum.TOOL_CALL, name, truncate(inputJson, maxChars()), null, null,
                    AgentStepStatusEnum.SUCCESS, null);
            state.listener.onToolCall(name, inputJson);

            long t0 = System.currentTimeMillis();
            boolean ok = true;
            String resultJson;
            try {
                Map<String, Object> output = executeTool(state, ctx, name, args);
                resultJson = toJson(output);
            } catch (Exception e) {
                ok = false;
                resultJson = toJson(Map.of("error", safeMessage(e)));
            }
            long elapsed = System.currentTimeMillis() - t0;
            String stored = truncate(resultJson, maxChars());
            saveStep(state, AgentStepTypeEnum.TOOL_RESULT, name, null, stored, null,
                    ok ? AgentStepStatusEnum.SUCCESS : AgentStepStatusEnum.FAILED, elapsed);
            state.listener.onToolResult(name, stored, ok, elapsed);
        }
        return buildObservationSummary(state, null);
    }

    // ==================== 公共辅助 ====================

    private Map<String, Object> executeTool(RunState state, AgentContext ctx, String name, Map<String, Object> args) throws Exception {
        AgentTool tool = toolRegistry.get(name);
        state.usedTools.add(name);
        Map<String, Object> output = tool.execute(ctx, args == null ? new LinkedHashMap<>() : args);
        if (output == null) {
            output = new LinkedHashMap<>();
        }
        state.observations.put(name, output);
        return output;
    }

    private void appendPlanSummary(RunState state, String addition) {
        if (!StringUtils.hasText(addition)) {
            return;
        }
        state.planSummary = StringUtils.hasText(state.planSummary) ? state.planSummary + " -> " + addition : addition;
    }

    private void saveStep(RunState state, AgentStepTypeEnum type, String toolName, String toolInput, String toolOutput,
                          String content, AgentStepStatusEnum status, Long durationMs) {
        AgentStep step = AgentStep.builder()
                .taskId(state.taskId)
                .stepOrder(++state.stepOrder)
                .stepType(type)
                .toolName(toolName)
                .toolInput(toolInput)
                .toolOutput(toolOutput)
                .content(content)
                .status(status == null ? AgentStepStatusEnum.SUCCESS : status)
                .durationMs(durationMs)
                .build();
        try {
            stepRepository.save(step);
        } catch (Exception e) {
            log.error("保存 Agent 步骤失败: taskId={}, type={}, err={}", state.taskId, type, e.getMessage());
        }
    }

    private Map<String, Object> parseArguments(String rawJson) throws Exception {
        if (!StringUtils.hasText(rawJson)) {
            return new LinkedHashMap<>();
        }
        Map<String, Object> parsed = objectMapper.readValue(rawJson, new TypeReference<LinkedHashMap<String, Object>>() {
        });
        return parsed == null ? new LinkedHashMap<>() : parsed;
    }

    private Map<String, Object> resolvePlaceholders(Map<String, Object> args, Map<String, Map<String, Object>> observations) {
        Map<String, Object> resolved = new LinkedHashMap<>();
        if (args == null) {
            return resolved;
        }
        for (Map.Entry<String, Object> e : args.entrySet()) {
            Object v = e.getValue();
            if (v instanceof String s) {
                Matcher m = PLACEHOLDER_PATTERN.matcher(s.trim());
                if (m.matches()) {
                    String tool = m.group(1);
                    String field = m.group(2);
                    Map<String, Object> obs = observations.get(tool);
                    Object value = obs == null ? null : obs.get(field);
                    resolved.put(e.getKey(), value == null ? "" : value);
                    continue;
                }
            }
            resolved.put(e.getKey(), v);
        }
        return resolved;
    }

    private String buildObservationSummary(RunState state, String prefix) {
        StringBuilder sb = new StringBuilder();
        if (StringUtils.hasText(prefix)) {
            sb.append(prefix).append("\n\n");
        }

        Map<String, Object> detect = state.observations.get("detect_language");
        if (detect != null) {
            sb.append("【语言检测】").append(nvl(detect.get("language")));
            if (detect.get("languageName") != null) {
                sb.append("（").append(detect.get("languageName")).append("）");
            }
            if (detect.get("confidence") != null) {
                sb.append("，置信度 ").append(detect.get("confidence"));
            }
            sb.append("\n\n");
        }

        Map<String, Object> tr = state.observations.get("translate_text");
        if (tr != null) {
            sb.append("【译文】").append(nvl(tr.get("translatedText"))).append("\n");
            sb.append("【翻译引擎】").append(nvl(tr.get("translationEngine"))).append("（状态：").append(nvl(tr.get("status"))).append("）\n");
            if (tr.get("errorMessage") != null && StringUtils.hasText(String.valueOf(tr.get("errorMessage")))) {
                sb.append("【翻译提示】").append(tr.get("errorMessage")).append("\n");
            }
            if (tr.get("note") != null && StringUtils.hasText(String.valueOf(tr.get("note")))) {
                sb.append("【说明】").append(tr.get("note")).append("\n");
            }
            sb.append("\n");
        }

        Map<String, Object> qa = state.observations.get("assess_quality");
        if (qa != null) {
            sb.append("【质量评估】综合 ").append(nvl(qa.get("overallScore"))).append(" 分");
            if (qa.get("qualityLevel") != null) {
                sb.append("（").append(qa.get("qualityLevel")).append("）");
            }
            sb.append("；准确性 ").append(nvl(qa.get("accuracyScore")))
                    .append(" / 流畅性 ").append(nvl(qa.get("fluencyScore")))
                    .append(" / 一致性 ").append(nvl(qa.get("consistencyScore")))
                    .append(" / 完整性 ").append(nvl(qa.get("completenessScore"))).append("\n");
            if (Boolean.TRUE.equals(qa.get("degraded"))) {
                sb.append("（注：当前为本地启发式评估");
                if (qa.get("note") != null) {
                    sb.append("，").append(qa.get("note"));
                }
                sb.append("）\n");
            }
            appendList(sb, "改进建议", qa.get("improvementSuggestions"));
            appendList(sb, "注意事项", qa.get("attentionPoints"));
            sb.append("\n");
        }

        Map<String, Object> polish = state.observations.get("polish_text");
        if (polish != null) {
            sb.append("【润色结果】").append(nvl(polish.get("polishedText"))).append("\n");
            if (polish.get("appliedTermsCount") != null) {
                sb.append("【术语命中】").append(polish.get("appliedTermsCount")).append(" 次\n");
            }
            if (polish.get("errorMessage") != null && StringUtils.hasText(String.valueOf(polish.get("errorMessage")))) {
                sb.append("【润色提示】").append(polish.get("errorMessage")).append("\n");
            }
            sb.append("\n");
        }

        Map<String, Object> term = state.observations.get("search_terminology");
        if (term != null) {
            sb.append("【术语检索】命中 ").append(nvl(term.get("total"))).append(" 条\n");
            Object itemsObj = term.get("items");
            if (itemsObj instanceof List<?> items) {
                int count = 0;
                for (Object item : items) {
                    if (count >= 5) {
                        break;
                    }
                    if (item instanceof Map<?, ?> m) {
                        sb.append("- ").append(nvl(m.get("sourceTerm"))).append(" => ").append(nvl(m.get("targetTerm")));
                        if (m.get("category") != null) {
                            sb.append("（").append(m.get("category")).append("）");
                        }
                        sb.append("\n");
                        count++;
                    }
                }
            }
            sb.append("\n");
        }

        Map<String, Object> add = state.observations.get("add_terminology");
        if (add != null) {
            sb.append("【新增术语】").append(nvl(add.get("sourceTerm"))).append(" => ").append(nvl(add.get("targetTerm")))
                    .append(Boolean.TRUE.equals(add.get("success")) ? "（已保存）" : "（未成功）").append("\n\n");
        }

        Map<String, Object> points = state.observations.get("get_points");
        if (points != null) {
            sb.append("【点数余额】").append(nvl(points.get("balance"))).append("\n\n");
        }

        if (state.observations.isEmpty()) {
            sb.append("未能获取工具执行结果，请稍后重试或检查服务配置。");
        }
        return sb.toString().trim();
    }

    private void appendList(StringBuilder sb, String label, Object listObj) {
        if (listObj instanceof List<?> list && !list.isEmpty()) {
            sb.append("【").append(label).append("】");
            sb.append(list.stream().map(String::valueOf).collect(Collectors.joining("；")));
            sb.append("\n");
        }
    }

    private int maxChars() {
        int v = agentProperties.getMaxToolResultChars();
        return v > 0 ? v : DEFAULT_MAX_CHARS;
    }

    private String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        if (max <= 0 || s.length() <= max) {
            return s;
        }
        return s.substring(0, max) + "...(truncated)";
    }

    private String nvl(Object v) {
        return v == null ? "—" : String.valueOf(v);
    }

    private String safeMessage(Throwable e) {
        if (e == null) {
            return "未知错误";
        }
        return StringUtils.hasText(e.getMessage()) ? e.getMessage() : e.getClass().getSimpleName();
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return String.valueOf(value);
        }
    }

    /** 单次任务执行期间的可变状态 */
    private static class RunState {
        final Long taskId;
        final AgentEventListener listener;
        final List<ChatMessage> messages = new ArrayList<>();
        final Map<String, Map<String, Object>> observations = new LinkedHashMap<>();
        final Set<String> usedTools = new LinkedHashSet<>();
        int stepOrder = 0;
        int totalTokens = 0;
        String planSummary;
        boolean fallback = false;
        String errorMessage;

        RunState(Long taskId, AgentEventListener listener) {
            this.taskId = taskId;
            this.listener = listener;
        }
    }

    /** 超过最大推理步数（视为任务失败，不走降级汇总） */
    private static class MaxStepsExceededException extends RuntimeException {
        MaxStepsExceededException(String message) {
            super(message);
        }
    }
}
