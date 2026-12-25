package cn.net.hbl.ai.translation.service.agent.tool;

import cn.net.hbl.ai.translation.service.agent.AgentContext;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Agent 工具注册表单元测试
 */
class AgentToolRegistryTest {

    private AgentTool fakeTool(String name) {
        return new AgentTool() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public String description() {
                return "desc-" + name;
            }

            @Override
            public Map<String, Object> inputSchema() {
                Map<String, Object> props = new LinkedHashMap<>();
                props.put("text", ToolInput.stringProp("输入文本"));
                return ToolInput.schema(props, "text");
            }

            @Override
            public Map<String, Object> execute(AgentContext ctx, Map<String, Object> input) {
                return Map.of("echo", String.valueOf(input.get("text")));
            }
        };
    }

    @Test
    void registryExposesToolsByNameAndOpenAiSchema() {
        AgentToolRegistry registry = new AgentToolRegistry(List.of(fakeTool("alpha"), fakeTool("beta")));

        assertEquals(2, registry.list().size());
        assertTrue(registry.contains("alpha"));
        assertFalse(registry.contains("gamma"));
        assertEquals("desc-alpha", registry.get("alpha").description());

        List<Map<String, Object>> openAiTools = registry.toOpenAiTools();
        assertEquals(2, openAiTools.size());
        Map<String, Object> first = openAiTools.get(0);
        assertEquals("function", first.get("type"));
        @SuppressWarnings("unchecked")
        Map<String, Object> fn = (Map<String, Object>) first.get("function");
        assertEquals("alpha", fn.get("name"));
        assertEquals("desc-alpha", fn.get("description"));
        @SuppressWarnings("unchecked")
        Map<String, Object> params = (Map<String, Object>) fn.get("parameters");
        assertEquals("object", params.get("type"));
        assertEquals(List.of("text"), params.get("required"));
    }

    @Test
    void getUnknownToolThrowsIllegalArgumentException() {
        AgentToolRegistry registry = new AgentToolRegistry(List.of(fakeTool("alpha")));
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> registry.get("missing"));
        assertTrue(ex.getMessage().contains("missing"));
    }

    @Test
    void registryToleratesEmptyAndNullToolList() {
        assertTrue(new AgentToolRegistry(List.of()).list().isEmpty());
        assertTrue(new AgentToolRegistry(null).list().isEmpty());
    }
}
