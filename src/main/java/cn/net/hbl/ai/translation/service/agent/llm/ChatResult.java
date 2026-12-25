package cn.net.hbl.ai.translation.service.agent.llm;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 模型一次响应的解析结果
 *
 * @author hbl
 * @version 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatResult {
    /** 文本回复（可能为空字符串或 null，视模型是否发起工具调用） */
    private String content;
    /** 工具调用列表（为空表示模型给出最终答复） */
    private List<ToolCall> toolCalls;
    private int promptTokens;
    private int completionTokens;
    private String finishReason;
}
