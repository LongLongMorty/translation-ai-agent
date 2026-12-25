package cn.net.hbl.ai.translation.dto.agent;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * AI Agent 步骤响应
 *
 * @author hbl
 * @version 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentStepResponse {
    private Long id;
    private Integer stepOrder;
    private String stepType;
    private String toolName;
    private String toolInput;
    private String toolOutput;
    private String content;
    private String status;
    private Long durationMs;
    private LocalDateTime createdAt;
}
