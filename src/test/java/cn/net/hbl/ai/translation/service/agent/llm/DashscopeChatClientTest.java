package cn.net.hbl.ai.translation.service.agent.llm;

import cn.net.hbl.ai.translation.config.AgentProperties;
import cn.net.hbl.ai.translation.config.DashscopeProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * DashscopeChatClient 请求构造 / 响应解析 / 配置判断 单元测试（不访问网络）
 */
class DashscopeChatClientTest {

    private DashscopeProperties props;
    private AgentProperties agentProps;
    private DashscopeChatClient client;

    @BeforeEach
    void setUp() {
        props = new DashscopeProperties();
        props.setApiKey("test-key");
        props.setBaseUrl("https://example.test/compatible-mode/v1/chat/completions");
        props.setTemperature(0.2);
        props.getChat().getOptions().setModel("qwen3-max");
        agentProps = new AgentProperties();
        agentProps.setTimeoutSeconds(5);
        client = new DashscopeChatClient(props, new ObjectMapper(), agentProps);
    }

    @Test
    void isConfiguredReflectsApiKey() {
        assertTrue(client.isConfigured());
        props.setApiKey("");
        assertFalse(client.isConfigured());
        props.setApiKey(null);
        assertFalse(client.isConfigured());
    }

    @Test
    void buildRequestBodyIncludesModelMessagesToolsAndTemperature() {
        List<ChatMessage> messages = List.of(
                ChatMessage.system("you are agent"),
                ChatMessage.user("translate hello"),
                ChatMessage.assistant("", List.of(ToolCall.builder()
                        .id("call_1").name("translate_text")
                        .arguments("{\"sourceText\":\"hello\",\"targetLanguage\":\"zh\"}").build())),
                ChatMessage.tool("call_1", "{\"translatedText\":\"你好\"}")
        );
        List<Map<String, Object>> tools = List.of(Map.of(
                "type", "function",
                "function", Map.of("name", "translate_text", "description", "translate", "parameters", Map.of("type", "object"))
        ));

        Map<String, Object> body = client.buildRequestBody(messages, tools);

        assertEquals("qwen3-max", body.get("model"));
        assertEquals(0.2, body.get("temperature"));
        assertEquals("auto", body.get("tool_choice"));
        assertNotNull(body.get("tools"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> payloads = (List<Map<String, Object>>) body.get("messages");
        assertEquals(4, payloads.size());

        assertEquals("system", payloads.get(0).get("role"));
        assertEquals("you are agent", payloads.get(0).get("content"));

        assertEquals("user", payloads.get(1).get("role"));
        assertEquals("translate hello", payloads.get(1).get("content"));

        assertEquals("assistant", payloads.get(2).get("role"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> toolCalls = (List<Map<String, Object>>) payloads.get(2).get("tool_calls");
        assertEquals(1, toolCalls.size());
        assertEquals("call_1", toolCalls.get(0).get("id"));
        assertEquals("function", toolCalls.get(0).get("type"));
        @SuppressWarnings("unchecked")
        Map<String, Object> fn = (Map<String, Object>) toolCalls.get(0).get("function");
        assertEquals("translate_text", fn.get("name"));
        assertEquals("{\"sourceText\":\"hello\",\"targetLanguage\":\"zh\"}", fn.get("arguments"));

        assertEquals("tool", payloads.get(3).get("role"));
        assertEquals("call_1", payloads.get(3).get("tool_call_id"));
        assertEquals("{\"translatedText\":\"你好\"}", payloads.get(3).get("content"));
    }

    @Test
    void buildRequestBodyOmitsToolsWhenEmptyAndUsesDefaultTemperature() {
        props.setTemperature(null);
        Map<String, Object> body = client.buildRequestBody(List.of(ChatMessage.user("hi")), List.of());
        assertFalse(body.containsKey("tools"));
        assertFalse(body.containsKey("tool_choice"));
        assertFalse(body.containsKey("temperature"));
        assertEquals("qwen3-max", body.get("model"));

        // Agent 专用模型未配置时复用普通模型；配置后 Agent 请求体切换为 agent-model
        props.setAgentModel("deepseek-v4.1-flash-1214");
        Map<String, Object> agentBody = client.buildRequestBody(List.of(ChatMessage.user("hi")), List.of());
        assertEquals("deepseek-v4.1-flash-1214", agentBody.get("model"));
    }

    @Test
    void parseResponseExtractsToolCallsContentAndUsage() {
        Map<String, Object> resp = Map.of(
                "choices", List.of(Map.of(
                        "finish_reason", "tool_calls",
                        "message", Map.of(
                                "role", "assistant",
                                "content", "",
                                "tool_calls", List.of(Map.of(
                                        "id", "call_abc",
                                        "type", "function",
                                        "function", Map.of(
                                                "name", "translate_text",
                                                "arguments", "{\"sourceText\":\"hi\",\"targetLanguage\":\"zh\"}"
                                        )
                                ))
                        )
                )),
                "usage", Map.of("prompt_tokens", 120, "completion_tokens", 30, "total_tokens", 150)
        );

        ChatResult result = client.parseResponse(resp);

        assertEquals("tool_calls", result.getFinishReason());
        assertEquals("", result.getContent());
        assertEquals(120, result.getPromptTokens());
        assertEquals(30, result.getCompletionTokens());
        assertEquals(1, result.getToolCalls().size());
        assertEquals("call_abc", result.getToolCalls().get(0).getId());
        assertEquals("translate_text", result.getToolCalls().get(0).getName());
        assertTrue(result.getToolCalls().get(0).getArguments().contains("targetLanguage"));
    }

    @Test
    void parseResponseExtractsPlainContentAndToleratesEmptyOrMissingFields() {
        Map<String, Object> resp = Map.of(
                "choices", List.of(Map.of(
                        "finish_reason", "stop",
                        "message", Map.of("role", "assistant", "content", "最终答复")
                ))
        );
        ChatResult result = client.parseResponse(resp);
        assertEquals("最终答复", result.getContent());
        assertTrue(result.getToolCalls().isEmpty());
        assertEquals(0, result.getPromptTokens());
        assertEquals("stop", result.getFinishReason());

        ChatResult empty = client.parseResponse(Map.of());
        assertNull(empty.getContent());
        assertTrue(empty.getToolCalls().isEmpty());
        assertEquals(0, empty.getCompletionTokens());
    }

    @Test
    void chatThrowsAgentLlmExceptionWhenApiKeyMissing() {
        props.setApiKey("");
        AgentLlmException ex = assertThrows(AgentLlmException.class,
                () -> client.chat(List.of(ChatMessage.user("hi")), List.of()));
        assertTrue(ex.getMessage().contains("DASHSCOPE_API_KEY") || ex.getMessage().contains("API Key"));
    }
}
