package cn.net.hbl.ai.translation.service.agent.tool;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * AI Agent 工具注册表
 *
 * <p>收集 Spring 容器中的全部 {@link AgentTool} 实现，提供按名获取与
 * OpenAI function calling 工具清单的转换（tools 字段）。
 *
 * @author hbl
 * @version 1.0.0
 */
@Slf4j
@Component
public class AgentToolRegistry {

    private final Map<String, AgentTool> tools = new LinkedHashMap<>();

    public AgentToolRegistry(List<AgentTool> toolList) {
        if (toolList != null) {
            for (AgentTool tool : toolList) {
                if (tool == null || tool.name() == null) {
                    continue;
                }
                if (tools.containsKey(tool.name())) {
                    log.warn("检测到重名 AI Agent 工具，后者覆盖前者: {}", tool.name());
                }
                tools.put(tool.name(), tool);
            }
        }
        log.info("AI Agent 工具注册完成，共 {} 个: {}", tools.size(), tools.keySet());
    }

    public List<AgentTool> list() {
        return new ArrayList<>(tools.values());
    }

    public boolean contains(String name) {
        return name != null && tools.containsKey(name);
    }

    public AgentTool get(String name) {
        AgentTool tool = tools.get(name);
        if (tool == null) {
            throw new IllegalArgumentException("未知工具: " + name);
        }
        return tool;
    }

    /**
     * 转换为 OpenAI Chat Completions 的 tools 数组
     */
    public List<Map<String, Object>> toOpenAiTools() {
        List<Map<String, Object>> result = new ArrayList<>();
        for (AgentTool tool : tools.values()) {
            Map<String, Object> function = new LinkedHashMap<>();
            function.put("name", tool.name());
            function.put("description", tool.description());
            function.put("parameters", tool.inputSchema());
            Map<String, Object> wrapper = new LinkedHashMap<>();
            wrapper.put("type", "function");
            wrapper.put("function", function);
            result.add(wrapper);
        }
        return result;
    }
}
