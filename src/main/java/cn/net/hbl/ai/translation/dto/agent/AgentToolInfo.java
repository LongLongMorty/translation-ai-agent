package cn.net.hbl.ai.translation.dto.agent;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * AI Agent 工具信息响应
 *
 * @author hbl
 * @version 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentToolInfo {
    private String name;
    private String description;
    private Map<String, Object> parameters;
}
