package cn.net.hbl.ai.translation.service.agent.tool;

import cn.net.hbl.ai.translation.dto.PolishRequest;
import cn.net.hbl.ai.translation.dto.PolishResponse;
import cn.net.hbl.ai.translation.dto.PolishedTermHit;
import cn.net.hbl.ai.translation.service.PolishService;
import cn.net.hbl.ai.translation.service.agent.AgentContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 译后润色工具
 *
 * @author hbl
 * @version 1.0.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PolishTextTool implements AgentTool {

    private final PolishService polishService;

    @Override
    public String name() {
        return "polish_text";
    }

    @Override
    public String description() {
        return "对机器翻译结果进行译后编辑与润色，结合术语库与风格要求提升译文质量；用户要求润色/优化译文时调用。";
    }

    @Override
    public Map<String, Object> inputSchema() {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("mtText", ToolInput.stringProp("待润色的机器翻译文本"));
        props.put("sourceText", ToolInput.stringProp("源文本（可选，用于对照）"));
        props.put("sourceLanguage", ToolInput.stringProp("源语言代码（可选）"));
        props.put("targetLanguage", ToolInput.stringProp("目标语言代码（可选）"));
        props.put("style", ToolInput.stringProp("风格要求（可选），如 正式书面/口语/学术"));
        return ToolInput.schema(props, "mtText");
    }

    @Override
    public Map<String, Object> execute(AgentContext ctx, Map<String, Object> input) throws Exception {
        String mtText = ToolInput.requiredString(input, "mtText");
        PolishRequest req = PolishRequest.builder()
                .mtText(mtText)
                .sourceText(ToolInput.optionalString(input, "sourceText", null))
                .sourceLanguage(ToolInput.optionalString(input, "sourceLanguage", null))
                .targetLanguage(ToolInput.optionalString(input, "targetLanguage", null))
                .style(ToolInput.optionalString(input, "style", null))
                .userId(ctx != null && ctx.getUserId() != null ? String.valueOf(ctx.getUserId()) : null)
                .build();

        PolishResponse resp = polishService.polish(req);
        Map<String, Object> out = new LinkedHashMap<>();
        if (resp == null) {
            out.put("polishedText", mtText);
            out.put("errorMessage", "润色服务返回空响应");
            return out;
        }
        out.put("polishedText", resp.getPolishedText());
        out.put("appliedTermsCount", resp.getAppliedTermsCount());
        out.put("qualityScore", resp.getQualityScore());
        if (resp.getErrorMessage() != null) {
            out.put("errorMessage", resp.getErrorMessage());
        }
        List<Map<String, Object>> hits = new ArrayList<>();
        if (resp.getTermHits() != null) {
            for (PolishedTermHit hit : resp.getTermHits()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("term", hit.getTerm());
                m.put("count", hit.getCount());
                hits.add(m);
            }
        }
        out.put("termHits", hits);
        return out;
    }
}
