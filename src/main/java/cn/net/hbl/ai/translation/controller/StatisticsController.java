package cn.net.hbl.ai.translation.controller;

import cn.net.hbl.ai.translation.dto.ApiResponse;
import cn.net.hbl.ai.translation.repository.DocumentTranslationRepository;
import cn.net.hbl.ai.translation.repository.TerminologyEntryRepository;
import cn.net.hbl.ai.translation.repository.TranslationRecordRepository;
import cn.net.hbl.ai.translation.security.UserContext;
import cn.net.hbl.ai.translation.service.PointsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 个人统计数据接口（当前登录用户维度的真实统计）
 */
@RestController
@RequestMapping("/api/statistics")
@RequiredArgsConstructor
public class StatisticsController {

    private final TranslationRecordRepository translationRecordRepository;
    private final DocumentTranslationRepository documentTranslationRepository;
    private final TerminologyEntryRepository terminologyEntryRepository;
    private final PointsService pointsService;

    private static final Map<String, String> LANG_LABELS = Map.ofEntries(
            Map.entry("ZH", "中文"), Map.entry("EN", "英语"), Map.entry("JA", "日语"), Map.entry("KO", "韩语"),
            Map.entry("FR", "法语"), Map.entry("DE", "德语"), Map.entry("ES", "西班牙语"), Map.entry("RU", "俄语"),
            Map.entry("AR", "阿拉伯语"), Map.entry("PT", "葡萄牙语"), Map.entry("AUTO", "自动检测")
    );

    private static final Map<String, String> ENGINE_LABELS = Map.of(
            "QWEN", "QWEN 大模型翻译",
            "ALIBABA_CLOUD", "阿里云机器翻译（ALIBABA_CLOUD）",
            "GOOGLE", "Google 翻译（历史记录）"
    );

    /**
     * 当前登录用户的累计统计概览
     */
    @GetMapping("/overview")
    public ApiResponse<Map<String, Object>> overview() {
        Long userId = UserContext.getUserId();
        if (userId == null) {
            throw new IllegalArgumentException("未登录");
        }
        long translations = translationRecordRepository.countByUserId(userId);
        long documents = documentTranslationRepository.countByUserId(userId);
        long characters = safe(translationRecordRepository.sumCharactersByUserId(userId))
                + safe(documentTranslationRepository.sumCharactersByUserId(userId));
        long terms = terminologyEntryRepository.countByUserId(userId);
        Double avgQuality = translationRecordRepository.getAverageQualityScoreByUserId(userId).orElse(null);
        long pointsBalance = pointsService.getBalance(userId);

        Map<String, Long> pairCounts = new LinkedHashMap<>();
        addCounts(pairCounts, translationRecordRepository.getLanguagePairCountsByUserId(userId));
        addCounts(pairCounts, documentTranslationRepository.getLanguagePairCountsByUserId(userId));
        long pairTotal = pairCounts.values().stream().mapToLong(Long::longValue).sum();
        List<Map<String, Object>> pairs = new ArrayList<>();
        pairCounts.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
                .limit(6)
                .forEach(e -> {
                    String[] parts = e.getKey().split("\\|", -1);
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("sourceLanguage", parts[0]);
                    item.put("targetLanguage", parts[1]);
                    item.put("pair", langLabel(parts[0]) + " → " + langLabel(parts[1]));
                    item.put("count", e.getValue());
                    item.put("percent", pairTotal > 0 ? Math.round(e.getValue() * 1000.0 / pairTotal) / 10.0 : 0.0);
                    pairs.add(item);
                });

        Map<String, Long> engineCounts = new LinkedHashMap<>();
        for (Object[] row : translationRecordRepository.getEngineCountsByUserId(userId)) {
            if (row == null || row.length < 2 || row[0] == null) {
                continue;
            }
            engineCounts.merge(String.valueOf(row[0]).toUpperCase(),
                    row[1] instanceof Number ? ((Number) row[1]).longValue() : 0L, Long::sum);
        }
        long engineTotal = engineCounts.values().stream().mapToLong(Long::longValue).sum();
        List<Map<String, Object>> engines = new ArrayList<>();
        engineCounts.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
                .forEach(e -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("engine", e.getKey());
                    item.put("label", ENGINE_LABELS.getOrDefault(e.getKey(), e.getKey()));
                    item.put("count", e.getValue());
                    item.put("percent", engineTotal > 0 ? Math.round(e.getValue() * 1000.0 / engineTotal) / 10.0 : 0.0);
                    engines.add(item);
                });

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("userId", userId);
        data.put("translations", translations);
        data.put("documents", documents);
        data.put("characters", characters);
        data.put("terms", terms);
        data.put("pointsBalance", pointsBalance);
        data.put("avgQuality", avgQuality == null ? null : Math.round(avgQuality * 10.0) / 10.0);
        data.put("languagePairs", pairs);
        data.put("engines", engines);
        data.put("generatedAt", LocalDateTime.now());
        return ApiResponse.success(data);
    }

    private static void addCounts(Map<String, Long> target, List<Object[]> rows) {
        if (rows == null) {
            return;
        }
        for (Object[] row : rows) {
            if (row == null || row.length < 3) {
                continue;
            }
            String source = row[0] == null ? "AUTO" : String.valueOf(row[0]).toUpperCase();
            String targetLang = row[1] == null ? "UNKNOWN" : String.valueOf(row[1]).toUpperCase();
            long count = row[2] instanceof Number ? ((Number) row[2]).longValue() : 0L;
            target.merge(source + "|" + targetLang, count, Long::sum);
        }
    }

    private static String langLabel(String code) {
        if (code == null) {
            return "未知";
        }
        return LANG_LABELS.getOrDefault(code.toUpperCase(), code);
    }

    private static long safe(Optional<Long> value) {
        return value == null ? 0L : value.orElse(0L);
    }
}
