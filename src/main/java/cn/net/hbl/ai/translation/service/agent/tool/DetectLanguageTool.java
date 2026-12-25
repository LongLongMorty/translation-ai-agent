package cn.net.hbl.ai.translation.service.agent.tool;

import cn.net.hbl.ai.translation.dto.LanguageDetectionResponse;
import cn.net.hbl.ai.translation.service.TranslationService;
import cn.net.hbl.ai.translation.service.agent.AgentContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 语言检测工具
 *
 * @author hbl
 * @version 1.0.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DetectLanguageTool implements AgentTool {

    private final TranslationService translationService;

    @Override
    public String name() {
        return "detect_language";
    }

    @Override
    public String description() {
        return "检测一段文本的语言代码与置信度；用户询问文本是什么语言时调用。";
    }

    @Override
    public Map<String, Object> inputSchema() {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("text", ToolInput.stringProp("待检测语言的文本"));
        return ToolInput.schema(props, "text");
    }

    @Override
    public Map<String, Object> execute(AgentContext ctx, Map<String, Object> input) throws Exception {
        String text = ToolInput.requiredString(input, "text");
        LanguageDetectionResponse resp = translationService.detectLanguage(text);

        Map<String, Object> out = new LinkedHashMap<>();
        if (resp == null) {
            out.put("success", false);
            out.put("errorMessage", "语言检测服务返回空响应");
            return out;
        }
        out.put("language", resp.getLanguage());
        out.put("languageName", resp.getLanguageName());
        out.put("confidence", resp.getConfidence());
        out.put("success", resp.getSuccess());
        out.put("processingTime", resp.getProcessingTime());
        if (resp.getErrorMessage() != null) {
            out.put("errorMessage", resp.getErrorMessage());
        }
        return out;
    }
}
