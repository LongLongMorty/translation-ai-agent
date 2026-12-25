package cn.net.hbl.ai.translation.service.agent.tool;

import cn.net.hbl.ai.translation.service.agent.AgentContext;

import java.util.Map;

/**
 * AI Agent 工具协议
 *
 * <p>每个工具声明名称、说明与 JSON Schema 入参，执行结果统一返回 Map（序列化为 JSON 后
 * 回填给模型，同时落入 agent_steps.tool_output）。
 *
 * @author hbl
 * @version 1.0.0
 */
public interface AgentTool {

    /** 工具名称（OpenAI function calling 的 function.name） */
    String name();

    /** 工具说明（提供给模型理解何时使用） */
    String description();

    /** JSON Schema 参数定义（type=object） */
    Map<String, Object> inputSchema();

    /**
     * 执行工具
     *
     * @param ctx   执行上下文（当前用户、任务等）
     * @param input 模型/规则生成的参数
     * @return 结构化结果（可为任意可 JSON 序列化 Map）
     * @throws Exception 参数非法或业务失败
     */
    Map<String, Object> execute(AgentContext ctx, Map<String, Object> input) throws Exception;
}
