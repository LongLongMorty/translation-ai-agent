package cn.net.hbl.ai.translation.service.agent.llm;

/**
 * AI Agent LLM 调用异常
 *
 * <p>统一封装模型未配置、HTTP 错误、超时与响应解析失败等异常，
 * 由编排器决定是否切换到规则降级路径。
 *
 * @author hbl
 * @version 1.0.0
 */
public class AgentLlmException extends RuntimeException {

    public AgentLlmException(String message) {
        super(message);
    }

    public AgentLlmException(String message, Throwable cause) {
        super(message, cause);
    }
}
