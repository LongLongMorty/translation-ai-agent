package cn.net.hbl.ai.translation.service.agent.llm;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 与 OpenAI 兼容 Chat Completions 对齐的消息模型
 *
 * @author hbl
 * @version 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatMessage {

    /** system / user / assistant / tool */
    private String role;
    private String content;
    /** role=tool 时对应 tool_call_id */
    private String toolCallId;
    /** 工具消息可选名称 */
    private String name;
    /** role=assistant 时模型请求的工具调用列表 */
    private List<ToolCall> toolCalls;

    public static ChatMessage system(String content) {
        return ChatMessage.builder().role("system").content(content).build();
    }

    public static ChatMessage user(String content) {
        return ChatMessage.builder().role("user").content(content).build();
    }

    public static ChatMessage assistant(String content, List<ToolCall> toolCalls) {
        return ChatMessage.builder().role("assistant").content(content).toolCalls(toolCalls).build();
    }

    public static ChatMessage tool(String toolCallId, String content) {
        return ChatMessage.builder().role("tool").toolCallId(toolCallId).content(content).build();
    }
}
