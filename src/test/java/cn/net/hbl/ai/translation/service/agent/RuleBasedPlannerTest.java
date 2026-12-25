package cn.net.hbl.ai.translation.service.agent;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 规则降级规划器单元测试
 */
class RuleBasedPlannerTest {

    private final RuleBasedPlanner planner = new RuleBasedPlanner();

    private AgentContext ctx() {
        return AgentContext.builder().userId(1L).sessionId("s1").taskId(1L).build();
    }

    @Test
    void defaultPlanTranslatesQuotedContentThenAssessesQuality() {
        String message = "把“人工智能正在改变世界”翻译成英文并评估质量";
        AgentPlan plan = planner.plan(ctx(), message);

        assertEquals("翻译 + 质量评估", plan.getSummary());
        assertEquals(2, plan.getCalls().size());

        PlannedToolCall translate = plan.getCalls().get(0);
        assertEquals("translate_text", translate.getName());
        assertEquals("人工智能正在改变世界", translate.getArguments().get("sourceText"));
        assertEquals("en", translate.getArguments().get("targetLanguage"));
        assertEquals("auto", translate.getArguments().get("sourceLanguage"));

        PlannedToolCall assess = plan.getCalls().get(1);
        assertEquals("assess_quality", assess.getName());
        assertEquals("人工智能正在改变世界", assess.getArguments().get("sourceText"));
        assertEquals("{{translate_text.translatedText}}", assess.getArguments().get("targetText"));
        assertEquals("en", assess.getArguments().get("targetLanguage"));
    }

    @Test
    void colonContentAndJapaneseTargetAreExtracted() {
        AgentPlan plan = planner.plan(ctx(), "翻译成日语：早上好");
        PlannedToolCall call = plan.getCalls().get(0);
        assertEquals("translate_text", call.getName());
        assertEquals("早上好", call.getArguments().get("sourceText"));
        assertEquals("ja", call.getArguments().get("targetLanguage"));
    }

    @Test
    void containsChineseDefaultsTargetToEnglishOtherwiseChinese() {
        AgentPlan zhToEn = planner.plan(ctx(), "请翻译这段文字：你好");
        assertEquals("en", zhToEn.getCalls().get(0).getArguments().get("targetLanguage"));

        AgentPlan enToZh = planner.plan(ctx(), "Bonjour tout le monde");
        assertEquals("zh", enToZh.getCalls().get(0).getArguments().get("targetLanguage"));
        assertEquals("Bonjour tout le monde", enToZh.getCalls().get(0).getArguments().get("sourceText"));
    }

    @Test
    void detectLanguageIntentProducesDetectToolOnly() {
        AgentPlan plan = planner.plan(ctx(), "检测这段文本是什么语言：Bonjour tout le monde");
        assertEquals(1, plan.getCalls().size());
        assertEquals("detect_language", plan.getCalls().get(0).getName());
        assertEquals("Bonjour tout le monde", plan.getCalls().get(0).getArguments().get("text"));
        assertEquals("语言检测", plan.getSummary());
    }

    @Test
    void terminologySearchIntentExtractsKeywordFromQuotes() {
        AgentPlan plan = planner.plan(ctx(), "帮我搜索术语「人工智能」");
        assertEquals(1, plan.getCalls().size());
        assertEquals("search_terminology", plan.getCalls().get(0).getName());
        assertEquals("人工智能", plan.getCalls().get(0).getArguments().get("keyword"));
    }

    @Test
    void polishIntentAppendsPolishStepWithStyle() {
        AgentPlan plan = planner.plan(ctx(), "把“你好”翻译成英文并润色成正式风格");
        List<PlannedToolCall> calls = plan.getCalls();
        assertEquals(3, calls.size());
        assertEquals("translate_text", calls.get(0).getName());
        assertEquals("assess_quality", calls.get(1).getName());
        assertEquals("polish_text", calls.get(2).getName());
        assertEquals("{{translate_text.translatedText}}", calls.get(2).getArguments().get("mtText"));
        assertEquals("正式书面风格", calls.get(2).getArguments().get("style"));
        assertEquals("翻译 + 质量评估 + 润色", plan.getSummary());
    }

    @Test
    void pointsQueryIntentProducesGetPoints() {
        AgentPlan plan = planner.plan(ctx(), "查询我的点数余额");
        assertEquals(1, plan.getCalls().size());
        assertEquals("get_points", plan.getCalls().get(0).getName());
    }

    @Test
    void contextTargetLanguageIsUsedWhenMessageHasNoLanguageKeyword() {
        AgentContext c = AgentContext.builder().userId(1L).sessionId("s").targetLanguage("fr").build();
        AgentPlan plan = planner.plan(c, "翻译：谢谢");
        Map<String, Object> args = plan.getCalls().get(0).getArguments();
        assertEquals("fr", args.get("targetLanguage"));
        assertEquals("谢谢", args.get("sourceText"));
    }
}
