package cn.net.hbl.ai.translation.service.agent.tool;

import cn.net.hbl.ai.translation.service.PointsService;
import cn.net.hbl.ai.translation.service.agent.AgentContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 点数余额查询工具
 *
 * @author hbl
 * @version 1.0.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GetPointsTool implements AgentTool {

    private final PointsService pointsService;

    @Override
    public String name() {
        return "get_points";
    }

    @Override
    public String description() {
        return "查询当前用户的点数余额；用户询问剩余点数/余额时调用。";
    }

    @Override
    public Map<String, Object> inputSchema() {
        return ToolInput.schema(new LinkedHashMap<>());
    }

    @Override
    public Map<String, Object> execute(AgentContext ctx, Map<String, Object> input) throws Exception {
        Long userId = ctx == null ? null : ctx.getUserId();
        long balance = userId == null ? 0L : pointsService.getBalance(userId);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("userId", userId);
        out.put("balance", balance);
        return out;
    }
}
