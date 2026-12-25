package cn.net.hbl.ai.translation.service.agent.llm;

import cn.net.hbl.ai.translation.config.AgentProperties;
import cn.net.hbl.ai.translation.config.DashscopeProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * DashScope（OpenAI 兼容模式）统一对话客户端
 *
 * <p>面向 AI Agent 的 LLM 调用封装：支持标准消息、function calling（tools/tool_calls）、
 * token 用量统计与统一异常处理。配置复用 {@code ai.dashscope.*}（{@link DashscopeProperties}）。
 *
 * @author hbl
 * @version 1.0.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DashscopeChatClient {

    private final DashscopeProperties properties;
    private final ObjectMapper objectMapper;
    private final AgentProperties agentProperties;

    private final WebClient webClient = WebClient.builder().build();

    /**
     * 是否已配置 API Key
     */
    public boolean isConfigured() {
        return properties != null && StringUtils.hasText(properties.getApiKey());
    }

    /**
     * 调用 Chat Completions（可选携带工具定义）
     *
     * @param messages 对话消息（system/user/assistant/tool）
     * @param tools    OpenAI 格式工具定义，可为空列表
     * @return 解析后的模型响应
     */
    @SuppressWarnings("unchecked")
    public ChatResult chat(List<ChatMessage> messages, List<Map<String, Object>> tools) {
        if (!isConfigured()) {
            throw new AgentLlmException("DashScope API Key 未配置，请设置环境变量 DASHSCOPE_API_KEY（ai.dashscope.api-key）");
        }
        if (messages == null || messages.isEmpty()) {
            throw new AgentLlmException("消息列表不能为空");
        }

        Map<String, Object> body = buildRequestBody(messages, tools);
        String url = properties.getBaseUrl();
        int timeoutSeconds = agentProperties.getTimeoutSeconds() > 0 ? agentProperties.getTimeoutSeconds() : 60;

        try {
            Map<String, Object> resp = webClient.post()
                    .uri(url)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .header("Authorization", "Bearer " + properties.getApiKey())
                    .bodyValue(body)
                    .retrieve()
                    .onStatus(HttpStatusCode::is4xxClientError, (ClientResponse r) ->
                            r.bodyToMono(String.class).flatMap(errBody -> {
                                log.error("Agent DashScope 4xx: status={}, body={}", r.statusCode(), errBody);
                                String hint = r.statusCode().value() == 401 ? "（鉴权失败，请检查 DASHSCOPE_API_KEY）" : "";
                                return Mono.error(new AgentLlmException("DashScope 请求失败: HTTP " + r.statusCode().value() + hint + " - " + errBody));
                            }))
                    .onStatus(HttpStatusCode::is5xxServerError, (ClientResponse r) ->
                            r.bodyToMono(String.class).flatMap(errBody -> {
                                log.error("Agent DashScope 5xx: status={}, body={}", r.statusCode(), errBody);
                                return Mono.error(new AgentLlmException("DashScope 服务异常: HTTP " + r.statusCode().value() + " - " + errBody));
                            }))
                    .bodyToMono(Map.class)
                    .block(Duration.ofSeconds(timeoutSeconds));

            if (resp == null) {
                throw new AgentLlmException("DashScope 返回空响应");
            }
            return parseResponse(resp);
        } catch (AgentLlmException e) {
            throw e;
        } catch (Exception e) {
            String msg = e.getMessage();
            if (msg != null && msg.contains("Timeout") || e.getClass().getSimpleName().contains("Timeout")) {
                throw new AgentLlmException("调用 DashScope 超时（" + timeoutSeconds + "s）", e);
            }
            throw new AgentLlmException("调用 DashScope 失败: " + msg, e);
        }
    }

    /**
     * 构造 OpenAI 兼容请求体（package-private 供单测）
     */
    Map<String, Object> buildRequestBody(List<ChatMessage> messages, List<Map<String, Object>> tools) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", properties.resolveAgentModel());

        List<Map<String, Object>> messagePayloads = new ArrayList<>();
        for (ChatMessage m : messages) {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("role", m.getRole());
            if ("tool".equals(m.getRole())) {
                payload.put("tool_call_id", m.getToolCallId());
                payload.put("content", m.getContent() == null ? "" : m.getContent());
                if (StringUtils.hasText(m.getName())) {
                    payload.put("name", m.getName());
                }
            } else if (m.getToolCalls() != null && !m.getToolCalls().isEmpty()) {
                payload.put("content", m.getContent() == null ? "" : m.getContent());
                List<Map<String, Object>> toolCalls = new ArrayList<>();
                for (ToolCall tc : m.getToolCalls()) {
                    Map<String, Object> fn = new LinkedHashMap<>();
                    fn.put("name", tc.getName());
                    fn.put("arguments", tc.getArguments() == null ? "{}" : tc.getArguments());
                    Map<String, Object> call = new LinkedHashMap<>();
                    call.put("id", tc.getId());
                    call.put("type", "function");
                    call.put("function", fn);
                    toolCalls.add(call);
                }
                payload.put("tool_calls", toolCalls);
            } else {
                payload.put("content", m.getContent() == null ? "" : m.getContent());
            }
            messagePayloads.add(payload);
        }
        body.put("messages", messagePayloads);

        if (properties.getTemperature() != null) {
            body.put("temperature", properties.getTemperature());
        }
        if (tools != null && !tools.isEmpty()) {
            body.put("tools", tools);
            body.put("tool_choice", "auto");
        }
        return body;
    }

    /**
     * 解析 Chat Completions 响应（package-private 供单测）
     */
    @SuppressWarnings("unchecked")
    ChatResult parseResponse(Map<String, Object> resp) {
        String content = null;
        List<ToolCall> toolCalls = Collections.emptyList();
        String finishReason = null;

        Object choicesObj = resp.get("choices");
        if (choicesObj instanceof List<?> choices && !choices.isEmpty()) {
            Object firstObj = choices.get(0);
            if (firstObj instanceof Map<?, ?> first) {
                Object fr = first.get("finish_reason");
                finishReason = fr == null ? null : String.valueOf(fr);
                Object messageObj = first.get("message");
                if (messageObj instanceof Map<?, ?> message) {
                    Object c = message.get("content");
                    content = c == null ? null : String.valueOf(c);
                    Object tcObj = message.get("tool_calls");
                    if (tcObj instanceof List<?> tcList && !tcList.isEmpty()) {
                        List<ToolCall> parsed = new ArrayList<>();
                        for (Object item : tcList) {
                            if (!(item instanceof Map<?, ?> tcMap)) continue;
                            String id = tcMap.get("id") == null ? null : String.valueOf(tcMap.get("id"));
                            String name = null;
                            String arguments = null;
                            Object fnObj = tcMap.get("function");
                            if (fnObj instanceof Map<?, ?> fn) {
                                name = fn.get("name") == null ? null : String.valueOf(fn.get("name"));
                                arguments = fn.get("arguments") == null ? null : String.valueOf(fn.get("arguments"));
                            }
                            if (StringUtils.hasText(name)) {
                                parsed.add(ToolCall.builder()
                                        .id(StringUtils.hasText(id) ? id : "call_" + parsed.size())
                                        .name(name)
                                        .arguments(arguments == null ? "{}" : arguments)
                                        .build());
                            }
                        }
                        toolCalls = parsed;
                    }
                }
            }
        }

        int promptTokens = 0;
        int completionTokens = 0;
        Object usageObj = resp.get("usage");
        if (usageObj instanceof Map<?, ?> usage) {
            promptTokens = toInt(usage.get("prompt_tokens"));
            completionTokens = toInt(usage.get("completion_tokens"));
        }

        return ChatResult.builder()
                .content(content)
                .toolCalls(toolCalls)
                .promptTokens(promptTokens)
                .completionTokens(completionTokens)
                .finishReason(finishReason)
                .build();
    }

    private int toInt(Object v) {
        if (v instanceof Number n) {
            return n.intValue();
        }
        if (v != null) {
            try {
                return Integer.parseInt(String.valueOf(v).trim());
            } catch (NumberFormatException ignored) {
            }
        }
        return 0;
    }

    /**
     * 将对象序列化为 JSON 字符串（供调用方构造 tool 消息 / 记录步骤使用）
     */
    public String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return String.valueOf(value);
        }
    }
}
