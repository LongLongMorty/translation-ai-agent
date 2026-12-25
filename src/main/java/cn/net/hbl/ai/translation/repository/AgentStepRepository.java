package cn.net.hbl.ai.translation.repository;

import cn.net.hbl.ai.translation.entity.AgentStep;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * AI Agent 步骤仓库
 *
 * @author hbl
 * @version 1.0.0
 */
@Repository
public interface AgentStepRepository extends JpaRepository<AgentStep, Long> {

    /** 按任务查询全部步骤（按执行顺序升序） */
    List<AgentStep> findByTaskIdOrderByStepOrderAsc(Long taskId);

    /** 删除任务下的全部步骤 */
    long deleteByTaskId(Long taskId);
}
