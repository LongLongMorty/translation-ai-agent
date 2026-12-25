package cn.net.hbl.ai.translation.service.agent;

/**
 * AI Agent 执行事件监听器（用于 SSE 流式推送步骤）
 *
 * @author hbl
 * @version 1.0.0
 */
public interface AgentEventListener {

    default void onPlan(String summary) {
    }

    default void onToolCall(String toolName, String inputJson) {
    }

    default void onToolResult(String toolName, String outputJson, boolean success, long durationMs) {
    }

    default void onFinal(String answer) {
    }

    default void onError(String message) {
    }

    /** 无操作监听器（同步接口使用） */
    AgentEventListener NOOP = new AgentEventListener() {
    };
}
