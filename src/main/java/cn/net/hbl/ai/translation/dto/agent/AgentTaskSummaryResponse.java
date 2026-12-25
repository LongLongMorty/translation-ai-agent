package cn.net.hbl.ai.translation.dto.agent;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * AI Agent 任务列表摘要响应
 *
 * @author hbl
 * @version 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentTaskSummaryResponse {
    private Long id;
    private String sessionId;
    private String title;
    private String prompt;
    private String status;
    private String finalAnswer;
    private Integer stepsCount;
    private String usedTools;
    private String model;
    private Boolean fallback;
    private Long durationMs;
    private LocalDateTime createdAt;
    private LocalDateTime completedAt;
}
