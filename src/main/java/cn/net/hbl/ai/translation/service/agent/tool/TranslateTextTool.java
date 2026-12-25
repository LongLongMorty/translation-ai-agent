package cn.net.hbl.ai.translation.service.agent.tool;

import cn.net.hbl.ai.translation.config.DashscopeProperties;
import cn.net.hbl.ai.translation.dto.TranslationRequest;
import cn.net.hbl.ai.translation.dto.TranslationResponse;
import cn.net.hbl.ai.translation.service.TranslationService;
import cn.net.hbl.ai.translation.service.agent.AgentContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 翻译工具：复用平台 {@link TranslationService}（含语言对校验、RAG、术语库与扣点逻辑）
 *
 * @author hbl
 * @version 1.0.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TranslateTextTool implements AgentTool {

    private final TranslationService translationService;
    private final DashscopeProperties dashscopeProperties;

    @Override
    public String name() {
        return "translate_text";
    }

    @Override
    public String description() {
        return "将文本翻译为目标语言，支持源语言自动检测、术语库约束与 RAG 上下文增强；当用户需要翻译时优先调用本工具。";
    }

    @Override
    public Map<String, Object> inputSchema() {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("sourceText", ToolInput.stringProp("待翻译的源文本"));
        props.put("sourceLanguage", ToolInput.stringProp("源语言代码，如 zh/en/ja；自动检测填 auto（默认 auto）"));
        props.put("targetLanguage", ToolInput.stringProp("目标语言代码，如 en/zh/ja/ko/fr/de/es/ru/ar/pt"));
        props.put("translationEngine", ToolInput.stringProp("可选翻译引擎：QWEN / ALIBABA_CLOUD / MOCK；不传时自动选择"));
        props.put("useTerminology", ToolInput.booleanProp("是否启用术语库约束，默认 true"));
        return ToolInput.schema(props, "sourceText", "targetLanguage");
    }

    @Override
    public Map<String, Object> execute(AgentContext ctx, Map<String, Object> input) throws Exception {
        String sourceText = ToolInput.requiredString(input, "sourceText");
        String targetLanguage = ToolInput.requiredString(input, "targetLanguage");
        String sourceLanguage = ToolInput.optionalString(input, "sourceLanguage", "auto");
        boolean useTerminology = Boolean.TRUE.equals(ToolInput.optionalBoolean(input, "useTerminology", true));
        String engine = ToolInput.optionalString(input, "translationEngine", null);
        if (engine == null) {
            engine = (dashscopeProperties != null && StringUtils.hasText(dashscopeProperties.getApiKey())) ? "QWEN" : "MOCK";
        }
        final String chosenEngine = engine;
        Long userId = ctx == null ? null : ctx.getUserId();

        TranslationResponse resp = translationService.translate(buildRequest(sourceText, sourceLanguage, targetLanguage,
                chosenEngine, useTerminology, userId));

        boolean anonymousRetry = false;
        if (userId != null && resp != null && "ERROR".equalsIgnoreCase(resp.getStatus()) && isPointsError(resp.getErrorMessage())) {
            log.info("Agent 翻译工具：用户点数/配额不足，降级为匿名翻译 userId={}", userId);
            resp = translationService.translate(buildRequest(sourceText, sourceLanguage, targetLanguage,
                    chosenEngine, useTerminology, null));
            anonymousRetry = true;
        }

        Map<String, Object> out = new LinkedHashMap<>();
        if (resp == null) {
            out.put("status", "ERROR");
            out.put("errorMessage", "翻译服务返回空响应");
            return out;
        }
        out.put("translatedText", resp.getTranslatedText());
        out.put("translationEngine", resp.getTranslationEngine());
        out.put("status", resp.getStatus());
        out.put("qualityScore", resp.getQualityScore());
        out.put("usedPoints", resp.getUsedPoints());
        out.put("pointsBalance", resp.getPointsBalance());
        out.put("characterCount", resp.getCharacterCount());
        if (resp.getErrorMessage() != null) {
            out.put("errorMessage", resp.getErrorMessage());
        }
        if (anonymousRetry) {
            out.put("note", "用户点数余额与会员配额不足，本次已按匿名方式完成翻译");
        } else if ("MOCK".equalsIgnoreCase(chosenEngine)) {
            out.put("note", "未配置大模型/机器翻译密钥，当前使用 Mock 演示引擎");
        }
        return out;
    }

    private TranslationRequest buildRequest(String sourceText, String sourceLanguage, String targetLanguage,
                                            String engine, boolean useTerminology, Long userId) {
        return TranslationRequest.builder()
                .sourceText(sourceText)
                .sourceLanguage(sourceLanguage)
                .targetLanguage(targetLanguage)
                .translationType("TEXT")
                .translationEngine(engine)
                .useTerminology(useTerminology)
                .useRag(true)
                .userId(userId)
                .build();
    }

    private boolean isPointsError(String msg) {
        return msg != null && (msg.contains("点数") || msg.contains("配额"));
    }
}
