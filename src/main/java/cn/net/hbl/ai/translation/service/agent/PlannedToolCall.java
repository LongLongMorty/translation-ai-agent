package cn.net.hbl.ai.translation.service.agent;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 规则降级计划中的单个工具调用
 *
 * @author hbl
 * @version 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlannedToolCall {
    private String name;
    private Map<String, Object> arguments;
}
