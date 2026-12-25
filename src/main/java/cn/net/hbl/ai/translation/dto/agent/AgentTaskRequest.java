package cn.net.hbl.ai.translation.dto.agent;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * AI Agent 任务请求
 *
 * @author hbl
 * @version 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentTaskRequest {

    /** 用户自然语言指令，例如：把“人工智能正在改变世界”翻译成英文并评估质量 */
    @NotBlank(message = "消息内容不能为空")
    @Size(max = 4000, message = "消息长度不能超过4000字符")
    private String message;

    /** 会话 ID（可选，不传则创建新会话；同一会话共享多轮记忆） */
    @Size(max = 64, message = "会话ID长度不能超过64字符")
    private String sessionId;

    /** 源语言提示（可选） */
    private String sourceLanguage;

    /** 目标语言提示（可选） */
    private String targetLanguage;
}
