package cn.net.hbl.ai.translation.enums;

/**
 * AI Agent 执行步骤类型枚举
 *
 * @author hbl
 * @version 1.0.0
 */
public enum AgentStepTypeEnum {
    /** 规划：模型决定下一步调用哪些工具，或规则规划 */
    PLAN,
    /** 工具调用请求（工具名 + 入参） */
    TOOL_CALL,
    /** 工具执行结果（出参） */
    TOOL_RESULT,
    /** 最终答复 */
    FINAL,
    /** 错误/降级说明 */
    ERROR
}
