package cn.net.hbl.ai.translation.entity;

import cn.net.hbl.ai.translation.enums.AgentTaskStatusEnum;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * AI Agent 任务实体
 *
 * <p>记录一次用户请求对应的完整 Agent 执行：输入、规划摘要、最终答复、
 * 使用工具、步数、模型、是否规则降级、token 消耗与耗时等。
 *
 * @author hbl
 * @version 1.0.0
 */
@Entity
@Table(name = "agent_tasks", indexes = {
        @Index(name = "idx_agent_tasks_user_created", columnList = "user_id, created_at"),
        @Index(name = "idx_agent_tasks_session", columnList = "user_id, session_id")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AgentTask {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 会话 ID：同一会话的多轮任务共享，用于加载历史上下文 */
    @Column(name = "session_id", nullable = false, length = 64)
    private String sessionId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "title", length = 200)
    private String title;

    @Column(name = "prompt", nullable = false, columnDefinition = "LONGTEXT")
    private String prompt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private AgentTaskStatusEnum status = AgentTaskStatusEnum.RUNNING;

    @Column(name = "plan_summary", columnDefinition = "TEXT")
    private String planSummary;

    @Column(name = "final_answer", columnDefinition = "LONGTEXT")
    private String finalAnswer;

    @Column(name = "steps_count", nullable = false)
    @Builder.Default
    private Integer stepsCount = 0;

    /** 使用过的工具名，逗号分隔 */
    @Column(name = "used_tools", length = 500)
    private String usedTools;

    @Column(name = "model", length = 100)
    private String model;

    /** 是否使用规则降级路径 */
    @Column(name = "fallback", nullable = false)
    @Builder.Default
    private Boolean fallback = false;

    @Column(name = "total_tokens", nullable = false)
    @Builder.Default
    private Integer totalTokens = 0;

    @Column(name = "duration_ms")
    private Long durationMs;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;
}
