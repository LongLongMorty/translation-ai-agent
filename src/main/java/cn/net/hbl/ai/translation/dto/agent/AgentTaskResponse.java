package cn.net.hbl.ai.translation.dto.agent;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * AI Agent 任务详情响应（含步骤时间线）
 *
 * @author hbl
 * @version 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentTaskResponse {
    private Long id;
    private String sessionId;
    private String title;
    private String prompt;
    private String status;
    private String planSummary;
    private String finalAnswer;
    private Integer stepsCount;
    private String usedTools;
    private String model;
    private Boolean fallback;
    private Integer totalTokens;
    private Long durationMs;
    private String errorMessage;
    private LocalDateTime createdAt;
    private LocalDateTime completedAt;
    private List<AgentStepResponse> steps;
}
