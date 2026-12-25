package cn.net.hbl.ai.translation.service.agent.tool;

import cn.net.hbl.ai.translation.entity.TerminologyEntry;
import cn.net.hbl.ai.translation.service.TerminologyService;
import cn.net.hbl.ai.translation.service.agent.AgentContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 术语检索工具
 *
 * @author hbl
 * @version 1.0.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SearchTerminologyTool implements AgentTool {

    private final TerminologyService terminologyService;

    @Override
    public String name() {
        return "search_terminology";
    }

    @Override
    public String description() {
        return "按关键词检索当前用户的术语库，返回匹配的源术语与目标术语；用户查询术语、确认术语译法时调用。";
    }

    @Override
    public Map<String, Object> inputSchema() {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("keyword", ToolInput.stringProp("术语关键词（源术语或目标术语片段）"));
        props.put("sourceLanguage", ToolInput.stringProp("源语言代码（可选）"));
        props.put("targetLanguage", ToolInput.stringProp("目标语言代码（可选）"));
        props.put("limit", ToolInput.intProp("最多返回条数，默认 5"));
        return ToolInput.schema(props, "keyword");
    }

    @Override
    public Map<String, Object> execute(AgentContext ctx, Map<String, Object> input) throws Exception {
        if (ctx == null || ctx.getUserId() == null) {
            throw new IllegalStateException("缺少用户上下文，无法检索术语库");
        }
        String keyword = ToolInput.requiredString(input, "keyword");
        String sourceLanguage = ToolInput.optionalString(input, "sourceLanguage", null);
        String targetLanguage = ToolInput.optionalString(input, "targetLanguage", null);
        int limit = ToolInput.optionalInt(input, "limit", 5);
        if (limit <= 0) {
            limit = 5;
        }
        if (limit > 50) {
            limit = 50;
        }

        Page<TerminologyEntry> page = terminologyService.searchTerminologyEntries(
                keyword, sourceLanguage, targetLanguage, null, null,
                String.valueOf(ctx.getUserId()), PageRequest.of(0, limit));

        List<Map<String, Object>> items = new ArrayList<>();
        if (page != null) {
            for (TerminologyEntry e : page.getContent()) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", e.getId());
                item.put("sourceTerm", e.getSourceTerm());
                item.put("targetTerm", e.getTargetTerm());
                item.put("sourceLanguage", e.getSourceLanguage());
                item.put("targetLanguage", e.getTargetLanguage());
                item.put("category", e.getCategory() == null ? null : e.getCategory().name());
                item.put("domain", e.getDomain());
                item.put("isActive", e.getIsActive());
                items.add(item);
            }
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", page == null ? 0 : page.getTotalElements());
        out.put("items", items);
        return out;
    }
}
