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
import cn.net.hbl.ai.translation.service.agent.tool.ToolInput;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

/**
 * Agent 编排器单元测试（Mock LLM / Repository，假工具，不访问网络与数据库）
 */
@ExtendWith(MockitoExtension.class)
class AgentOrchestratorTest {

    @Mock
    private DashscopeChatClient chatClient;
    @Mock
    private AgentTaskRepository taskRepository;
    @Mock
    private AgentStepRepository stepRepository;

    private AgentProperties agentProperties;
    private DashscopeProperties dashscopeProperties;
    private AgentOrchestrator orchestrator;
    private final List<AgentStep> savedSteps = new ArrayList<>();

    private AgentTool fakeTranslateTool() {
        return new AgentTool() {
            @Override
            public String name() {
                return "translate_text";
            }

            @Override
            public String description() {
                return "fake translate";
            }

            @Override
            public Map<String, Object> inputSchema() {
                Map<String, Object> props = new LinkedHashMap<>();
                props.put("sourceText", ToolInput.stringProp("source"));
                props.put("targetLanguage", ToolInput.stringProp("target"));
                return ToolInput.schema(props, "sourceText", "targetLanguage");
            }

            @Override
            public Map<String, Object> execute(AgentContext ctx, Map<String, Object> input) {
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("translatedText", "[FAKE-TRANSLATION] " + input.get("sourceText"));
                out.put("translationEngine", "QWEN");
                out.put("status", "COMPLETED");
                return out;
            }
        };
    }

    private AgentTool fakeAssessTool() {
        return new AgentTool() {
            @Override
            public String name() {
                return "assess_quality";
            }

            @Override
            public String description() {
                return "fake quality assessment";
            }

            @Override
            public Map<String, Object> inputSchema() {
                Map<String, Object> props = new LinkedHashMap<>();
                props.put("sourceText", ToolInput.stringProp("source"));
                props.put("targetText", ToolInput.stringProp("target"));
                return ToolInput.schema(props, "sourceText", "targetText");
            }

            @Override
            public Map<String, Object> execute(AgentContext ctx, Map<String, Object> input) {
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("overallScore", 88);
                out.put("qualityLevel", "良好");
                out.put("accuracyScore", 90);
                out.put("fluencyScore", 86);
                out.put("consistencyScore", 88);
                out.put("completenessScore", 85);
                out.put("receivedTargetText", input.get("targetText"));
                return out;
            }
        };
    }

    @BeforeEach
    void setUp() {
        agentProperties = new AgentProperties();
        agentProperties.setMaxSteps(4);
        agentProperties.setHistoryWindow(0);
        agentProperties.setMaxToolResultChars(2000);
        dashscopeProperties = new DashscopeProperties();
        dashscopeProperties.setApiKey("test-key");
        dashscopeProperties.getChat().getOptions().setModel("qwen3-max");

        AgentToolRegistry registry = new AgentToolRegistry(List.of(fakeTranslateTool(), fakeAssessTool()));
        RuleBasedPlanner planner = new RuleBasedPlanner();
        orchestrator = new AgentOrchestrator(chatClient, registry, planner, taskRepository, stepRepository,
                new ObjectMapper(), agentProperties, dashscopeProperties);

        savedSteps.clear();
        lenient().when(taskRepository.save(any(AgentTask.class))).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(stepRepository.save(any(AgentStep.class))).thenAnswer(inv -> {
            AgentStep s = inv.getArgument(0);
            savedSteps.add(s);
            return s;
        });
    }

    private AgentTask newTask() {
        return AgentTask.builder()
                .id(10L).sessionId("session-1").userId(7L).prompt("hello").title("hello")
                .status(AgentTaskStatusEnum.RUNNING).build();
    }

    private AgentContext ctx() {
        return AgentContext.builder().userId(7L).sessionId("session-1").taskId(10L).build();
    }

    @Test
    void llmToolCallLoopExecutesToolAndReturnsFinalAnswer() {
        when(chatClient.isConfigured()).thenReturn(true);
        ChatResult first = ChatResult.builder()
                .content("")
                .toolCalls(List.of(ToolCall.builder()
                        .id("call_1").name("translate_text")
                        .arguments("{\"sourceText\":\"hello\",\"targetLanguage\":\"zh\"}")
                        .build()))
                .promptTokens(100).completionTokens(20)
                .finishReason("tool_calls").build();
        ChatResult second = ChatResult.builder()
                .content("最终答复：你好")
                .toolCalls(List.of())
                .promptTokens(150).completionTokens(30)
                .finishReason("stop").build();
        when(chatClient.chat(anyList(), anyList())).thenReturn(first, second);

        AgentTask result = orchestrator.execute(newTask(), ctx(), "translate hello", null);

        assertEquals(AgentTaskStatusEnum.COMPLETED, result.getStatus());
        assertEquals("最终答复：你好", result.getFinalAnswer());
        assertFalse(result.getFallback());
        assertEquals("translate_text", result.getUsedTools());
        assertEquals(300, result.getTotalTokens());
        assertEquals("qwen3-max", result.getModel());
        assertNotNull(result.getCompletedAt());
        assertNotNull(result.getDurationMs());
        assertNull(result.getErrorMessage());

        List<AgentStepTypeEnum> types = savedSteps.stream().map(AgentStep::getStepType).collect(Collectors.toList());
        assertEquals(List.of(AgentStepTypeEnum.PLAN, AgentStepTypeEnum.TOOL_CALL, AgentStepTypeEnum.TOOL_RESULT,
                AgentStepTypeEnum.FINAL), types);
        assertEquals(result.getStepsCount(), savedSteps.size());
        assertTrue(savedSteps.get(2).getToolOutput().contains("[FAKE-TRANSLATION] hello"));
        assertTrue(savedSteps.get(3).getContent().contains("最终答复：你好"));
        verify(chatClient, times(2)).chat(anyList(), anyList());
    }

    @Test
    void llmExceptionFallsBackToRulePlannerAndExecutesToolPipeline() {
        when(chatClient.isConfigured()).thenReturn(true);
        when(chatClient.chat(anyList(), anyList())).thenThrow(new AgentLlmException("network down"));

        String message = "把“人工智能正在改变世界”翻译成英文并评估质量";
        AgentTask result = orchestrator.execute(newTask(), ctx(), message, null);

        assertEquals(AgentTaskStatusEnum.COMPLETED, result.getStatus());
        assertTrue(result.getFallback());
        assertTrue(result.getErrorMessage().contains("network down"));
        assertEquals("translate_text,assess_quality", result.getUsedTools());
        assertTrue(result.getFinalAnswer().contains("【译文】[FAKE-TRANSLATION] 人工智能正在改变世界"));
        assertTrue(result.getFinalAnswer().contains("【质量评估】综合 88 分"));

        List<AgentStepTypeEnum> types = savedSteps.stream().map(AgentStep::getStepType).collect(Collectors.toList());
        assertTrue(types.contains(AgentStepTypeEnum.ERROR));
        assertTrue(types.contains(AgentStepTypeEnum.PLAN));
        assertTrue(types.contains(AgentStepTypeEnum.FINAL));
        assertTrue(types.contains(AgentStepTypeEnum.TOOL_CALL));
        assertTrue(types.contains(AgentStepTypeEnum.TOOL_RESULT));

        // 验证占位符已被真实工具结果替换
        AgentStep assessResult = savedSteps.stream()
                .filter(s -> s.getStepType() == AgentStepTypeEnum.TOOL_RESULT && "assess_quality".equals(s.getToolName()))
                .findFirst().orElseThrow();
        assertTrue(assessResult.getToolOutput().contains("[FAKE-TRANSLATION] 人工智能正在改变世界"));
    }

    @Test
    void unconfiguredApiKeySkipsLlmAndUsesRuleFallback() {
        when(chatClient.isConfigured()).thenReturn(false);

        AgentTask result = orchestrator.execute(newTask(), ctx(), "把“你好”翻译成英文", null);

        assertEquals(AgentTaskStatusEnum.COMPLETED, result.getStatus());
        assertTrue(result.getFallback());
        assertTrue(result.getFinalAnswer().contains("【译文】[FAKE-TRANSLATION] 你好"));
        verify(chatClient, never()).chat(anyList(), anyList());
        assertEquals("translate_text,assess_quality", result.getUsedTools());
    }

    @Test
    void exceedingMaxStepsMarksTaskFailed() {
        when(chatClient.isConfigured()).thenReturn(true);
        agentProperties.setMaxSteps(2);
        ChatResult loop = ChatResult.builder()
                .content("")
                .toolCalls(List.of(ToolCall.builder()
                        .id("call_x").name("translate_text")
                        .arguments("{\"sourceText\":\"loop\",\"targetLanguage\":\"zh\"}")
                        .build()))
                .finishReason("tool_calls").build();
        when(chatClient.chat(anyList(), anyList())).thenReturn(loop);

        AgentTask result = orchestrator.execute(newTask(), ctx(), "loop forever", null);

        assertEquals(AgentTaskStatusEnum.FAILED, result.getStatus());
        assertTrue(result.getFinalAnswer().contains("超过最大推理步数"));
        assertTrue(result.getErrorMessage().contains("超过最大推理步数"));
        assertTrue(savedSteps.stream().anyMatch(s -> s.getStepType() == AgentStepTypeEnum.ERROR
                && s.getStatus() == AgentStepStatusEnum.FAILED));
    }

    @Test
    void invalidToolArgumentsAreRecordedAsFailedStepAndLoopContinues() {
        when(chatClient.isConfigured()).thenReturn(true);
        ChatResult badArgs = ChatResult.builder()
                .content("")
                .toolCalls(List.of(ToolCall.builder()
                        .id("call_bad").name("translate_text").arguments("not-a-json").build()))
                .finishReason("tool_calls").build();
        ChatResult finalResult = ChatResult.builder()
                .content("已处理：参数格式错误，请重试")
                .toolCalls(List.of())
                .finishReason("stop").build();
        when(chatClient.chat(anyList(), anyList())).thenReturn(badArgs, finalResult);

        AgentTask result = orchestrator.execute(newTask(), ctx(), "bad json", null);

        assertEquals(AgentTaskStatusEnum.COMPLETED, result.getStatus());
        assertTrue(result.getFinalAnswer().contains("参数格式错误"));
        assertTrue(savedSteps.stream().anyMatch(s -> s.getStepType() == AgentStepTypeEnum.TOOL_RESULT
                && s.getStatus() == AgentStepStatusEnum.FAILED
                && s.getToolOutput() != null && s.getToolOutput().contains("不是合法 JSON")));
    }

    @Test
    void unknownToolIsReportedAsToolErrorAndLlmCanRecover() {
        when(chatClient.isConfigured()).thenReturn(true);
        ChatResult unknownTool = ChatResult.builder()
                .content("")
                .toolCalls(List.of(ToolCall.builder()
                        .id("call_unknown").name("no_such_tool").arguments("{}").build()))
                .finishReason("tool_calls").build();
        ChatResult finalResult = ChatResult.builder()
                .content("该工具不可用，已改为直接回复")
                .toolCalls(List.of())
                .finishReason("stop").build();
        when(chatClient.chat(anyList(), anyList())).thenReturn(unknownTool, finalResult);

        AgentTask result = orchestrator.execute(newTask(), ctx(), "use unknown tool", null);

        assertEquals(AgentTaskStatusEnum.COMPLETED, result.getStatus());
        assertEquals("该工具不可用，已改为直接回复", result.getFinalAnswer());
        AgentStep failedTool = savedSteps.stream()
                .filter(s -> s.getStepType() == AgentStepTypeEnum.TOOL_RESULT)
                .findFirst().orElseThrow();
        assertEquals(AgentStepStatusEnum.FAILED, failedTool.getStatus());
        assertTrue(failedTool.getToolOutput().contains("未知工具"));
    }

    @Test
    void messageSequenceSentToLlmContainsSystemAndUserMessages() {
        when(chatClient.isConfigured()).thenReturn(true);
        ChatResult finalResult = ChatResult.builder().content("直接回答").toolCalls(List.of()).build();
        when(chatClient.chat(anyList(), anyList())).thenReturn(finalResult);

        orchestrator.execute(newTask(), ctx(), "你好", null);

        @SuppressWarnings("unchecked")
        org.mockito.ArgumentCaptor<List<ChatMessage>> captor = org.mockito.ArgumentCaptor.forClass(List.class);
        verify(chatClient).chat(captor.capture(), anyList());
        List<ChatMessage> messages = captor.getValue();
        assertEquals(2, messages.size());
        assertEquals("system", messages.get(0).getRole());
        assertTrue(messages.get(0).getContent().contains("translate_text"));
        assertEquals("user", messages.get(1).getRole());
        assertEquals("你好", messages.get(1).getContent());
    }
}
