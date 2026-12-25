package cn.net.hbl.ai.translation.service;

import cn.net.hbl.ai.translation.dto.agent.AgentTaskRequest;
import cn.net.hbl.ai.translation.dto.agent.AgentTaskResponse;
import cn.net.hbl.ai.translation.dto.agent.AgentTaskSummaryResponse;
import cn.net.hbl.ai.translation.dto.agent.AgentToolInfo;
import cn.net.hbl.ai.translation.entity.AgentStep;
import cn.net.hbl.ai.translation.entity.AgentTask;
import cn.net.hbl.ai.translation.entity.User;
import cn.net.hbl.ai.translation.enums.AgentStepStatusEnum;
import cn.net.hbl.ai.translation.enums.AgentStepTypeEnum;
import cn.net.hbl.ai.translation.enums.AgentTaskStatusEnum;
import cn.net.hbl.ai.translation.repository.AgentStepRepository;
import cn.net.hbl.ai.translation.repository.AgentTaskRepository;
import cn.net.hbl.ai.translation.security.UserContext;
import cn.net.hbl.ai.translation.service.agent.AgentContext;
import cn.net.hbl.ai.translation.service.agent.AgentEventListener;
import cn.net.hbl.ai.translation.service.agent.AgentOrchestrator;
import cn.net.hbl.ai.translation.service.agent.tool.AgentTool;
import cn.net.hbl.ai.translation.service.agent.tool.AgentToolRegistry;
import cn.net.hbl.ai.translation.service.agent.tool.ToolInput;
import cn.net.hbl.ai.translation.service.impl.AgentServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * AgentServiceImpl 单元测试
 */
@ExtendWith(MockitoExtension.class)
class AgentServiceImplTest {

    @Mock
    private AgentOrchestrator orchestrator;
    @Mock
    private AgentTaskRepository taskRepository;
    @Mock
    private AgentStepRepository stepRepository;
    @Mock
    private AgentToolRegistry toolRegistry;

    private AgentServiceImpl service;
    private final AtomicLong idSeq = new AtomicLong(100L);

    @BeforeEach
    void setUp() {
        User user = new User();
        user.setId(7L);
        user.setUsername("tester");
        UserContext.set(user);

        Executor directExecutor = Runnable::run;
        service = new AgentServiceImpl(orchestrator, taskRepository, stepRepository, toolRegistry,
                new ObjectMapper(), directExecutor);

        lenient().when(taskRepository.save(any(AgentTask.class))).thenAnswer(inv -> {
            AgentTask t = inv.getArgument(0);
            if (t.getId() == null) {
                t.setId(idSeq.incrementAndGet());
            }
            return t;
        });
        lenient().when(orchestrator.execute(any(AgentTask.class), any(AgentContext.class), anyString(), any(AgentEventListener.class)))
                .thenAnswer(inv -> {
                    AgentTask t = inv.getArgument(0);
                    t.setStatus(AgentTaskStatusEnum.COMPLETED);
                    t.setFinalAnswer("已完成");
                    t.setStepsCount(2);
                    t.setUsedTools("translate_text");
                    t.setDurationMs(12L);
                    t.setCompletedAt(LocalDateTime.now());
                    return t;
                });
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void runTaskRequiresLogin() {
        UserContext.clear();
        AgentTaskRequest req = AgentTaskRequest.builder().message("翻译").build();
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> service.runTask(req));
        assertTrue(ex.getMessage().contains("未登录"));
    }

    @Test
    void runTaskRejectsBlankMessage() {
        AgentTaskRequest req = AgentTaskRequest.builder().message("   ").build();
        assertThrows(IllegalArgumentException.class, () -> service.runTask(req));
    }

    @Test
    void runTaskCreatesTaskCallsOrchestratorAndMapsSteps() {
        when(taskRepository.save(any(AgentTask.class))).thenAnswer(inv -> {
            AgentTask t = inv.getArgument(0);
            // 校验“创建任务”落库时的初始状态（后续编排器桩会复用同一对象并更新为 COMPLETED）
            assertEquals(AgentTaskStatusEnum.RUNNING, t.getStatus());
            t.setId(101L);
            return t;
        });
        AgentStep s1 = AgentStep.builder().id(1L).taskId(101L).stepOrder(1).stepType(AgentStepTypeEnum.PLAN)
                .content("模型决策：调用工具 [translate_text]").status(AgentStepStatusEnum.SUCCESS).build();
        AgentStep s2 = AgentStep.builder().id(2L).taskId(101L).stepOrder(2).stepType(AgentStepTypeEnum.FINAL)
                .content("已完成").status(AgentStepStatusEnum.SUCCESS).build();
        when(stepRepository.findByTaskIdOrderByStepOrderAsc(101L)).thenReturn(List.of(s1, s2));

        AgentTaskRequest req = AgentTaskRequest.builder().message("把你好翻译成英文").build();
        AgentTaskResponse resp = service.runTask(req);

        assertEquals(101L, resp.getId());
        assertNotNull(resp.getSessionId());
        assertEquals("COMPLETED", resp.getStatus());
        assertEquals("已完成", resp.getFinalAnswer());
        assertEquals(2, resp.getSteps().size());
        assertEquals("PLAN", resp.getSteps().get(0).getStepType());
        assertEquals("FINAL", resp.getSteps().get(1).getStepType());

        ArgumentCaptor<AgentTask> taskCaptor = ArgumentCaptor.forClass(AgentTask.class);
        verify(taskRepository).save(taskCaptor.capture());
        AgentTask saved = taskCaptor.getValue();
        assertEquals(7L, saved.getUserId());
        assertEquals("把你好翻译成英文", saved.getPrompt());
        assertEquals("把你好翻译成英文", saved.getTitle());

        ArgumentCaptor<AgentContext> ctxCaptor = ArgumentCaptor.forClass(AgentContext.class);
        verify(orchestrator).execute(any(AgentTask.class), ctxCaptor.capture(), eq("把你好翻译成英文"), any(AgentEventListener.class));
        assertEquals(7L, ctxCaptor.getValue().getUserId());
        assertEquals(101L, ctxCaptor.getValue().getTaskId());
    }

    @Test
    void runTaskKeepsProvidedSessionId() {
        when(stepRepository.findByTaskIdOrderByStepOrderAsc(anyLong())).thenReturn(List.of());
        AgentTaskRequest req = AgentTaskRequest.builder().message("你好").sessionId("session-abc").build();
        AgentTaskResponse resp = service.runTask(req);
        assertEquals("session-abc", resp.getSessionId());
    }

    @Test
    void getTaskReturnsOwnedTaskAndThrowsWhenMissing() {
        AgentTask task = AgentTask.builder().id(20L).userId(7L).sessionId("s").prompt("p")
                .status(AgentTaskStatusEnum.COMPLETED).finalAnswer("done").build();
        when(taskRepository.findByIdAndUserId(20L, 7L)).thenReturn(Optional.of(task));
        when(stepRepository.findByTaskIdOrderByStepOrderAsc(20L)).thenReturn(List.of());

        AgentTaskResponse resp = service.getTask(20L);
        assertEquals(20L, resp.getId());
        assertEquals("done", resp.getFinalAnswer());
        assertTrue(resp.getSteps().isEmpty());

        when(taskRepository.findByIdAndUserId(404L, 7L)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> service.getTask(404L));
    }

    @Test
    void listTasksMapsSummariesAndClampsPaging() {
        String longAnswer = "答".repeat(200);
        AgentTask task = AgentTask.builder().id(30L).userId(7L).sessionId("s").prompt("p").title("标题")
                .status(AgentTaskStatusEnum.COMPLETED).finalAnswer(longAnswer).stepsCount(3)
                .usedTools("translate_text,assess_quality").fallback(false).durationMs(100L).build();
        Page<AgentTask> page = new PageImpl<>(List.of(task), PageRequest.of(0, 10), 1);
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        when(taskRepository.findByUserIdOrderByCreatedAtDesc(eq(7L), pageableCaptor.capture())).thenReturn(page);

        Page<AgentTaskSummaryResponse> result = service.listTasks(-5, 500);

        assertEquals(1, result.getTotalElements());
        AgentTaskSummaryResponse summary = result.getContent().get(0);
        assertEquals(30L, summary.getId());
        assertEquals(120 + 3, summary.getFinalAnswer().length());
        assertTrue(summary.getFinalAnswer().endsWith("..."));
        assertEquals(0, pageableCaptor.getValue().getPageNumber());
        assertEquals(50, pageableCaptor.getValue().getPageSize());
    }

    @Test
    void listToolsMapsRegistryEntries() {
        AgentTool tool = new AgentTool() {
            @Override
            public String name() {
                return "demo_tool";
            }

            @Override
            public String description() {
                return "演示工具";
            }

            @Override
            public Map<String, Object> inputSchema() {
                Map<String, Object> props = new LinkedHashMap<>();
                props.put("text", ToolInput.stringProp("文本"));
                return ToolInput.schema(props, "text");
            }

            @Override
            public Map<String, Object> execute(AgentContext ctx, Map<String, Object> input) {
                return Map.of();
            }
        };
        when(toolRegistry.list()).thenReturn(List.of(tool));

        List<AgentToolInfo> tools = service.listTools();
        assertEquals(1, tools.size());
        assertEquals("demo_tool", tools.get(0).getName());
        assertEquals("演示工具", tools.get(0).getDescription());
        assertEquals("object", tools.get(0).getParameters().get("type"));
    }

    @Test
    void streamTaskReturnsEmitterAndRunsOrchestratorAsync() {
        SseEmitter emitter = service.streamTask(AgentTaskRequest.builder().message("把你好翻译成英文").build());
        assertNotNull(emitter);
        verify(orchestrator).execute(any(AgentTask.class), any(AgentContext.class), eq("把你好翻译成英文"), any(AgentEventListener.class));
    }
}
