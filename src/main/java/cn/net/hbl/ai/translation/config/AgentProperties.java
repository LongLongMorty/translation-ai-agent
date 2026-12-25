package cn.net.hbl.ai.translation.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * AI Agent 配置属性
 *
 * <p>映射 {@code app.agent.*} 配置项，用于控制智能体的推理步数、超时、
 * 多轮记忆窗口与工具结果落库长度。
 *
 * @author hbl
 * @version 1.0.0
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "app.agent")
public class AgentProperties {

    /** 单次任务允许的最大推理步数（防止 Agent 死循环） */
    private int maxSteps = 6;

    /** 单次 LLM 请求超时时间（秒） */
    private int timeoutSeconds = 60;

    /** 多轮记忆窗口：同一会话加载的历史任务条数 */
    private int historyWindow = 10;

    /** 单个工具入参/出参落库的最大字符数（超出截断） */
    private int maxToolResultChars = 4000;
}
