package cn.net.hbl.ai.translation.service;

import cn.net.hbl.ai.translation.dto.agent.AgentTaskRequest;
import cn.net.hbl.ai.translation.dto.agent.AgentTaskResponse;
import cn.net.hbl.ai.translation.dto.agent.AgentTaskSummaryResponse;
import cn.net.hbl.ai.translation.dto.agent.AgentToolInfo;
import org.springframework.data.domain.Page;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

/**
 * AI Agent 服务接口
 *
 * @author hbl
 * @version 1.0.0
 */
public interface AgentService {

    /** 同步执行一次 Agent 任务并返回最终结果与步骤 */
    AgentTaskResponse runTask(AgentTaskRequest request);

    /** 异步执行任务并通过 SSE 推送步骤事件（plan / tool_call / tool_result / final / error） */
    SseEmitter streamTask(AgentTaskRequest request);

    /** 查询当前用户的任务详情（含步骤时间线） */
    AgentTaskResponse getTask(Long id);

    /** 当前用户的任务列表（分页） */
    Page<AgentTaskSummaryResponse> listTasks(int page, int size);

    /** 可用工具清单（名称、说明、参数 JSON Schema） */
    List<AgentToolInfo> listTools();
}
