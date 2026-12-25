package cn.net.hbl.ai.translation.service.agent;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * AI Agent 工具执行上下文
 *
 * @author hbl
 * @version 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentContext {
    /** 当前登录用户 ID（工具调用按用户隔离） */
    private Long userId;
    /** 会话 ID */
    private String sessionId;
    /** 任务 ID */
    private Long taskId;
    /** 可选的源语言提示 */
    private String sourceLanguage;
    /** 可选的目标语言提示 */
    private String targetLanguage;
}
