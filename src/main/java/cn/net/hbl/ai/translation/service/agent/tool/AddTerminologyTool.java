package cn.net.hbl.ai.translation.service.agent.tool;

import cn.net.hbl.ai.translation.entity.TerminologyEntry;
import cn.net.hbl.ai.translation.service.TerminologyService;
import cn.net.hbl.ai.translation.service.agent.AgentContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 新增术语工具
 *
 * @author hbl
 * @version 1.0.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AddTerminologyTool implements AgentTool {

    private final TerminologyService terminologyService;

    @Override
    public String name() {
        return "add_terminology";
    }

    @Override
    public String description() {
        return "向当前用户的术语库新增一条术语记录；当用户明确要求添加/保存术语时调用。";
    }

    @Override
    public Map<String, Object> inputSchema() {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("sourceTerm", ToolInput.stringProp("源术语"));
        props.put("targetTerm", ToolInput.stringProp("目标术语"));
        props.put("sourceLanguage", ToolInput.stringProp("源语言代码，如 zh/en"));
        props.put("targetLanguage", ToolInput.stringProp("目标语言代码，如 en/zh"));
        props.put("category", ToolInput.stringProp("术语分类：TECHNOLOGY/BUSINESS/MEDICAL/LEGAL/FINANCE/EDUCATION/SCIENCE/GENERAL，默认 GENERAL"));
        props.put("domain", ToolInput.stringProp("领域标签（可选）"));
        props.put("definition", ToolInput.stringProp("术语定义（可选）"));
        props.put("context", ToolInput.stringProp("使用语境（可选）"));
        return ToolInput.schema(props, "sourceTerm", "targetTerm", "sourceLanguage", "targetLanguage");
    }

    @Override
    public Map<String, Object> execute(AgentContext ctx, Map<String, Object> input) throws Exception {
        if (ctx == null || ctx.getUserId() == null) {
            throw new IllegalStateException("缺少用户上下文，无法新增术语");
        }
        String sourceTerm = ToolInput.requiredString(input, "sourceTerm");
        String targetTerm = ToolInput.requiredString(input, "targetTerm");
        String sourceLanguage = ToolInput.requiredString(input, "sourceLanguage");
        String targetLanguage = ToolInput.requiredString(input, "targetLanguage");
        String category = ToolInput.optionalString(input, "category", "GENERAL").toUpperCase(Locale.ROOT);
        String domain = ToolInput.optionalString(input, "domain", "");
        String definition = ToolInput.optionalString(input, "definition", "");
        String context = ToolInput.optionalString(input, "context", "");

        TerminologyEntry entry = terminologyService.createTerminologyEntry(
                sourceTerm, targetTerm, sourceLanguage, targetLanguage,
                category, domain, definition, context, String.valueOf(ctx.getUserId()));

        Map<String, Object> out = new LinkedHashMap<>();
        if (entry == null) {
            out.put("success", false);
            out.put("errorMessage", "术语创建失败");
            return out;
        }
        out.put("success", true);
        out.put("id", entry.getId());
        out.put("sourceTerm", entry.getSourceTerm());
        out.put("targetTerm", entry.getTargetTerm());
        out.put("sourceLanguage", entry.getSourceLanguage());
        out.put("targetLanguage", entry.getTargetLanguage());
        out.put("category", entry.getCategory() == null ? category : entry.getCategory().name());
        return out;
    }
}
