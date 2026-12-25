package cn.net.hbl.ai.translation.repository;

import cn.net.hbl.ai.translation.enums.AgentTaskStatusEnum;
import cn.net.hbl.ai.translation.entity.AgentTask;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * AI Agent 任务仓库
 *
 * @author hbl
 * @version 1.0.0
 */
@Repository
public interface AgentTaskRepository extends JpaRepository<AgentTask, Long> {

    /** 当前用户的任务分页列表（按创建时间倒序） */
    Page<AgentTask> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    /** 按 ID + 用户查询（防止越权访问他人任务） */
    Optional<AgentTask> findByIdAndUserId(Long id, Long userId);

    /** 加载同一会话最近的历史任务（用于多轮记忆窗口） */
    List<AgentTask> findByUserIdAndSessionIdAndStatusOrderByCreatedAtDesc(
            Long userId, String sessionId, AgentTaskStatusEnum status, Pageable pageable);
}
