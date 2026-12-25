package cn.net.hbl.ai.translation.service.agent.llm;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 模型返回的一次工具调用请求
 *
 * @author hbl
 * @version 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ToolCall {
    /** 工具调用 ID（回填 role=tool 消息时使用） */
    private String id;
    /** 工具名称 */
    private String name;
    /** 模型生成的 JSON 参数文本 */
    private String arguments;
}
