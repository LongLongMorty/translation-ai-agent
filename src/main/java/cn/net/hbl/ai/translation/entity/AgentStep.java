package cn.net.hbl.ai.translation.entity;

import cn.net.hbl.ai.translation.enums.AgentStepStatusEnum;
import cn.net.hbl.ai.translation.enums.AgentStepTypeEnum;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * AI Agent 执行步骤实体
 *
 * <p>记录一次任务中的规划、工具调用、工具结果、最终答复与错误等步骤，
 * 用于过程追踪、问题排查与前端步骤时间线展示。
 *
 * @author hbl
 * @version 1.0.0
 */
@Entity
@Table(name = "agent_steps", indexes = {
        @Index(name = "idx_agent_steps_task_order", columnList = "task_id, step_order")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AgentStep {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "task_id", nullable = false)
    private Long taskId;

    @Column(name = "step_order", nullable = false)
    private Integer stepOrder;

    @Enumerated(EnumType.STRING)
    @Column(name = "step_type", nullable = false, length = 20)
    private AgentStepTypeEnum stepType;

    @Column(name = "tool_name", length = 100)
    private String toolName;

    @Column(name = "tool_input", columnDefinition = "LONGTEXT")
    private String toolInput;

    @Column(name = "tool_output", columnDefinition = "LONGTEXT")
    private String toolOutput;

    /** 文本内容：规划摘要 / 最终答复 / 错误信息等 */
    @Column(name = "content", columnDefinition = "LONGTEXT")
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private AgentStepStatusEnum status = AgentStepStatusEnum.SUCCESS;

    @Column(name = "duration_ms")
    private Long durationMs;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
