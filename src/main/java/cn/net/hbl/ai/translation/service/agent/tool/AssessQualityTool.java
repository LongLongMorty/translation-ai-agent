package cn.net.hbl.ai.translation.service.agent.tool;

import cn.net.hbl.ai.translation.dto.QualityAssessmentRequest;
import cn.net.hbl.ai.translation.dto.QualityAssessmentResponse;
import cn.net.hbl.ai.translation.service.QualityAssessmentService;
import cn.net.hbl.ai.translation.service.agent.AgentContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 翻译质量评估工具
 *
 * <p>优先调用平台质量评估服务（DashScope LLM）；当未配置 API Key 或调用异常时，
 * 使用本地启发式规则给出兜底评分，保证 Agent 在离线/降级场景下仍可演示。
 *
 * @author hbl
 * @version 1.0.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AssessQualityTool implements AgentTool {

    private final QualityAssessmentService qualityAssessmentService;

    @Override
    public String name() {
        return "assess_quality";
    }

    @Override
    public String description() {
        return "从准确性、流畅性、一致性、完整性四个维度评估源文本与译文的翻译质量，并给出改进建议；翻译完成后可调用。";
    }

    @Override
    public Map<String, Object> inputSchema() {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("sourceText", ToolInput.stringProp("源文本"));
        props.put("targetText", ToolInput.stringProp("待评估的译文"));
        props.put("sourceLanguage", ToolInput.stringProp("源语言代码或 auto（可选）"));
        props.put("targetLanguage", ToolInput.stringProp("目标语言代码"));
        return ToolInput.schema(props, "sourceText", "targetText", "targetLanguage");
    }

    @Override
    public Map<String, Object> execute(AgentContext ctx, Map<String, Object> input) throws Exception {
        String sourceText = ToolInput.requiredString(input, "sourceText");
        String targetText = ToolInput.requiredString(input, "targetText");
        String sourceLanguage = ToolInput.optionalString(input, "sourceLanguage", "auto");
        String targetLanguage = ToolInput.requiredString(input, "targetLanguage");

        QualityAssessmentRequest req = QualityAssessmentRequest.builder()
                .sourceText(sourceText)
                .targetText(targetText)
                .sourceLanguage(sourceLanguage)
                .targetLanguage(targetLanguage)
                .mode("AUTOMATIC")
                .save(false)
                .build();

        try {
            QualityAssessmentResponse resp = qualityAssessmentService.assess(req);
            Map<String, Object> out = new LinkedHashMap<>();
            if (resp == null) {
                return heuristic(sourceText, targetText, "质量评估服务返回空响应");
            }
            out.put("overallScore", resp.getOverallScore());
            out.put("accuracyScore", resp.getAccuracyScore());
            out.put("fluencyScore", resp.getFluencyScore());
            out.put("consistencyScore", resp.getConsistencyScore());
            out.put("completenessScore", resp.getCompletenessScore());
            out.put("qualityLevel", resp.getQualityLevel());
            out.put("improvementSuggestions", resp.getImprovementSuggestions());
            out.put("attentionPoints", resp.getAttentionPoints());
            out.put("strengths", resp.getStrengths());
            out.put("assessmentEngine", resp.getAssessmentEngine());
            out.put("degraded", false);
            return out;
        } catch (Exception e) {
            log.warn("大模型质量评估不可用，使用本地启发式评估: {}", e.getMessage());
            return heuristic(sourceText, targetText, e.getMessage());
        }
    }

    private Map<String, Object> heuristic(String sourceText, String targetText, String reason) {
        int srcLen = sourceText == null ? 0 : sourceText.replaceAll("\\s+", "").length();
        int tgtLen = targetText == null ? 0 : targetText.replaceAll("\\s+", "").length();
        double ratio = srcLen == 0 ? 0.0 : (double) tgtLen / srcLen;

        int accuracy = 75;
        int fluency = 80;
        int consistency = 78;
        int completeness = (int) Math.max(40, Math.min(100, Math.round(70 + Math.min(30, ratio * 30))));
        int overall = (int) Math.round(accuracy * 0.4 + fluency * 0.3 + consistency * 0.2 + completeness * 0.1);
        String level = overall >= 90 ? "优秀" : overall >= 80 ? "良好" : overall >= 70 ? "中等" : overall >= 60 ? "及格" : "需要改进";

        List<String> suggestions = new ArrayList<>();
        suggestions.add("配置 DASHSCOPE_API_KEY 后可获得基于大模型的细粒度评估");
        suggestions.add("建议人工复核专有名词与术语一致性");
        List<String> attention = new ArrayList<>();
        attention.add("核对数字、日期与专有名词翻译是否准确");
        attention.add("检查长句拆分与目标语言表达习惯");
        List<String> strengths = new ArrayList<>();
        strengths.add("译文长度与原文比例基本合理");
        strengths.add("整体信息结构完整");

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("overallScore", overall);
        out.put("accuracyScore", accuracy);
        out.put("fluencyScore", fluency);
        out.put("consistencyScore", consistency);
        out.put("completenessScore", completeness);
        out.put("qualityLevel", level);
        out.put("improvementSuggestions", suggestions);
        out.put("attentionPoints", attention);
        out.put("strengths", strengths);
        out.put("assessmentEngine", "HEURISTIC");
        out.put("degraded", true);
        out.put("note", (reason == null || reason.isBlank()) ? "未配置大模型或调用失败" : "原因：" + reason);
        return out;
    }
}
