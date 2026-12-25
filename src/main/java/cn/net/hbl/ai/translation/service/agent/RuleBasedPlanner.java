package cn.net.hbl.ai.translation.service.agent;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 规则降级规划器
 *
 * <p>当未配置大模型 API Key 或模型调用失败时，根据关键词把用户指令映射为一组确定性的工具调用，
 * 保证 AI Agent 的“规划—工具调用—结果汇总”链路在离线环境下仍可演示。
 *
 * @author hbl
 * @version 1.0.0
 */
@Component
public class RuleBasedPlanner {

    private static final Pattern QUOTE_PATTERN = Pattern.compile("[“\"]([^”\"]+)[”\"]|「([^」]+)」|『([^』]+)』");
    private static final Pattern BA_PATTERN = Pattern.compile(
            "^(?:请|请帮我|帮我)?(?:把)?(.+?)(?:翻译成|翻译为|译成|译为|翻译一下|translate\\s+to|translate).*$",
            Pattern.CASE_INSENSITIVE);

    /** 语言关键词 → 语言代码（按出现位置最靠后的关键词为准） */
    private static final Map<String, String> LANGUAGE_KEYWORDS = new LinkedHashMap<>();

    static {
        LANGUAGE_KEYWORDS.put("英文", "en");
        LANGUAGE_KEYWORDS.put("英语", "en");
        LANGUAGE_KEYWORDS.put("english", "en");
        LANGUAGE_KEYWORDS.put("中文", "zh");
        LANGUAGE_KEYWORDS.put("汉语", "zh");
        LANGUAGE_KEYWORDS.put("chinese", "zh");
        LANGUAGE_KEYWORDS.put("日语", "ja");
        LANGUAGE_KEYWORDS.put("日文", "ja");
        LANGUAGE_KEYWORDS.put("日本語", "ja");
        LANGUAGE_KEYWORDS.put("japanese", "ja");
        LANGUAGE_KEYWORDS.put("韩语", "ko");
        LANGUAGE_KEYWORDS.put("韩文", "ko");
        LANGUAGE_KEYWORDS.put("한국어", "ko");
        LANGUAGE_KEYWORDS.put("korean", "ko");
        LANGUAGE_KEYWORDS.put("法语", "fr");
        LANGUAGE_KEYWORDS.put("法文", "fr");
        LANGUAGE_KEYWORDS.put("french", "fr");
        LANGUAGE_KEYWORDS.put("德语", "de");
        LANGUAGE_KEYWORDS.put("德文", "de");
        LANGUAGE_KEYWORDS.put("german", "de");
        LANGUAGE_KEYWORDS.put("西班牙语", "es");
        LANGUAGE_KEYWORDS.put("spanish", "es");
        LANGUAGE_KEYWORDS.put("俄语", "ru");
        LANGUAGE_KEYWORDS.put("俄文", "ru");
        LANGUAGE_KEYWORDS.put("russian", "ru");
        LANGUAGE_KEYWORDS.put("阿拉伯语", "ar");
        LANGUAGE_KEYWORDS.put("arabic", "ar");
        LANGUAGE_KEYWORDS.put("葡萄牙语", "pt");
        LANGUAGE_KEYWORDS.put("portuguese", "pt");
    }

    /**
     * 根据用户消息生成工具调用计划
     */
    public AgentPlan plan(AgentContext ctx, String message) {
        String text = message == null ? "" : message.trim();
        String lower = text.toLowerCase(Locale.ROOT);
        List<PlannedToolCall> calls = new ArrayList<>();

        // 1) 语言检测意图
        if (containsAny(lower, "检测语言", "什么语言", "哪种语言", "识别语言", "detect language", "language detect")) {
            Map<String, Object> args = new LinkedHashMap<>();
            args.put("text", extractContent(text));
            calls.add(PlannedToolCall.builder().name("detect_language").arguments(args).build());
            return AgentPlan.builder().summary("语言检测").calls(calls).build();
        }

        // 2) 术语检索意图（明确要添加术语时不走检索）
        boolean addIntent = containsAny(text, "添加术语", "新增术语", "加入术语", "保存术语", "录入术语");
        if (!addIntent && (containsAny(text, "搜索术语", "查术语", "查找术语", "术语查询", "术语检索")
                || (text.contains("术语库") && !containsAny(text, "添加", "新增", "加入")))) {
            Map<String, Object> args = new LinkedHashMap<>();
            args.put("keyword", extractKeyword(text));
            args.put("limit", 5);
            if (ctx != null && StringUtils.hasText(ctx.getSourceLanguage())) {
                args.put("sourceLanguage", ctx.getSourceLanguage());
            }
            if (ctx != null && StringUtils.hasText(ctx.getTargetLanguage())) {
                args.put("targetLanguage", ctx.getTargetLanguage());
            }
            calls.add(PlannedToolCall.builder().name("search_terminology").arguments(args).build());
            return AgentPlan.builder().summary("术语检索").calls(calls).build();
        }

        // 3) 点数查询意图
        if (containsAny(text, "点数", "余额", "积分") && containsAny(text, "多少", "查询", "还剩", "剩余", "查看")) {
            calls.add(PlannedToolCall.builder().name("get_points").arguments(new LinkedHashMap<>()).build());
            return AgentPlan.builder().summary("点数查询").calls(calls).build();
        }

        // 4) 默认：翻译 + 质量评估（可选润色）
        String content = extractContent(text);
        String targetLang = resolveTargetLanguage(text, ctx == null ? null : ctx.getTargetLanguage(), content);
        String sourceLang = (ctx != null && StringUtils.hasText(ctx.getSourceLanguage())) ? ctx.getSourceLanguage() : "auto";

        Map<String, Object> translateArgs = new LinkedHashMap<>();
        translateArgs.put("sourceText", content);
        translateArgs.put("sourceLanguage", sourceLang);
        translateArgs.put("targetLanguage", targetLang);
        calls.add(PlannedToolCall.builder().name("translate_text").arguments(translateArgs).build());

        Map<String, Object> assessArgs = new LinkedHashMap<>();
        assessArgs.put("sourceText", content);
        assessArgs.put("targetText", "{{translate_text.translatedText}}");
        assessArgs.put("sourceLanguage", sourceLang);
        assessArgs.put("targetLanguage", targetLang);
        calls.add(PlannedToolCall.builder().name("assess_quality").arguments(assessArgs).build());

        boolean polish = containsAny(lower, "润色", "优化译文", "译后编辑", "post-edit", "post edit");
        if (polish) {
            Map<String, Object> polishArgs = new LinkedHashMap<>();
            polishArgs.put("mtText", "{{translate_text.translatedText}}");
            polishArgs.put("sourceText", content);
            polishArgs.put("sourceLanguage", sourceLang);
            polishArgs.put("targetLanguage", targetLang);
            if (text.contains("正式")) {
                polishArgs.put("style", "正式书面风格");
            } else if (text.contains("学术")) {
                polishArgs.put("style", "学术论文风格");
            } else if (text.contains("口语")) {
                polishArgs.put("style", "口语化表达");
            }
            calls.add(PlannedToolCall.builder().name("polish_text").arguments(polishArgs).build());
        }

        String summary = polish ? "翻译 + 质量评估 + 润色" : "翻译 + 质量评估";
        return AgentPlan.builder().summary(summary).calls(calls).build();
    }

    /**
     * 从用户消息中抽取待处理文本：引号内容 > 冒号后内容 > “把 X 翻译成…” > 去掉指令前缀
     */
    public String extractContent(String message) {
        if (message == null) {
            return "";
        }
        String text = message.trim();
        if (text.isEmpty()) {
            return text;
        }
        // 1) 引号内文本
        Matcher qm = QUOTE_PATTERN.matcher(text);
        while (qm.find()) {
            for (int i = 1; i <= qm.groupCount(); i++) {
                if (qm.group(i) != null && !qm.group(i).trim().isEmpty()) {
                    return qm.group(i).trim();
                }
            }
        }
        // 2) 冒号后文本（去掉后面的指令尾巴）
        int colon = -1;
        int idxZh = text.indexOf('：');
        int idxEn = text.indexOf(':');
        if (idxZh >= 0) {
            colon = idxZh;
        }
        if (idxEn >= 0 && (colon < 0 || idxEn < colon)) {
            colon = idxEn;
        }
        if (colon >= 0) {
            String after = text.substring(colon + 1).trim();
            if (!after.isEmpty()) {
                String cleaned = after.replaceFirst("(，|,|\\s)*(并|然后)?(请)?(帮我)?(进行)?(翻译成|翻译为|译成|译为|质量评估|评估|润色|检测语言).*$", "").trim();
                return cleaned.isEmpty() ? after : cleaned;
            }
        }
        // 3) “把 X 翻译成 Y”
        Matcher pm = BA_PATTERN.matcher(text);
        if (pm.matches()) {
            String g = pm.group(1) == null ? "" : pm.group(1).trim();
            if (!g.isEmpty()) {
                return g;
            }
        }
        // 4) 去掉常见指令前缀
        String s = text.replaceFirst("^(请|请帮我|帮我|请你|麻烦)?", "");
        s = s.replaceFirst("^(翻译|translate)(一下)?(这段|以下)?(文本|文字|内容|句子)?[：:]?\\s*", "").trim();
        return s.isEmpty() ? text : s;
    }

    /**
     * 抽取术语检索关键词：引号内容 > 冒号后内容 > 去掉触发词
     */
    public String extractKeyword(String message) {
        if (message == null) {
            return "";
        }
        String text = message.trim();
        Matcher qm = QUOTE_PATTERN.matcher(text);
        while (qm.find()) {
            for (int i = 1; i <= qm.groupCount(); i++) {
                if (qm.group(i) != null && !qm.group(i).trim().isEmpty()) {
                    return qm.group(i).trim();
                }
            }
        }
        int idxZh = text.indexOf('：');
        int idxEn = text.indexOf(':');
        int colon = idxZh >= 0 ? idxZh : idxEn;
        if (colon >= 0) {
            String after = text.substring(colon + 1).trim();
            if (!after.isEmpty()) {
                return after;
            }
        }
        String k = text.replaceAll("(?i)(请|帮我|搜索|查找|查询|检索|查|看一下|一下|术语库|术语检索|术语查询|查术语|搜索术语|查找术语|术语|中的|里的)", " ");
        k = k.replaceAll("[，。,.!?！？：:；;\\s]+", " ").trim();
        return k.isEmpty() ? text : k;
    }

    /**
     * 解析目标语言：优先消息中最后出现的语言关键词，其次上下文提示，否则按内容判断（中文→en，其他→zh）
     */
    public String resolveTargetLanguage(String message, String ctxTargetLanguage, String content) {
        if (message != null) {
            String lower = message.toLowerCase(Locale.ROOT);
            String matchedCode = null;
            int lastIndex = -1;
            for (Map.Entry<String, String> e : LANGUAGE_KEYWORDS.entrySet()) {
                String key = e.getKey();
                int from = 0;
                while (true) {
                    int pos = lower.indexOf(key, from);
                    if (pos < 0) {
                        break;
                    }
                    if (pos > lastIndex) {
                        lastIndex = pos;
                        matchedCode = e.getValue();
                    }
                    from = pos + key.length();
                }
            }
            if (matchedCode != null) {
                return matchedCode;
            }
        }
        if (StringUtils.hasText(ctxTargetLanguage) && !"auto".equalsIgnoreCase(ctxTargetLanguage.trim())) {
            return ctxTargetLanguage.trim().toLowerCase(Locale.ROOT);
        }
        return containsChinese(content) ? "en" : "zh";
    }

    private boolean containsChinese(String text) {
        if (text == null) {
            return false;
        }
        return text.codePoints().anyMatch(cp -> cp >= 0x4E00 && cp <= 0x9FFF);
    }

    private boolean containsAny(String text, String... keys) {
        if (text == null) {
            return false;
        }
        for (String k : keys) {
            if (k != null && text.contains(k)) {
                return true;
            }
        }
        return false;
    }
}
