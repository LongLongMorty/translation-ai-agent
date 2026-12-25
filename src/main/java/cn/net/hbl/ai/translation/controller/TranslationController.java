package cn.net.hbl.ai.translation.controller;

import cn.net.hbl.ai.translation.dto.*;
import cn.net.hbl.ai.translation.entity.TranslationRecord;
import cn.net.hbl.ai.translation.service.TranslationService;
import cn.net.hbl.ai.translation.service.PolishService;
import cn.net.hbl.ai.translation.security.UserContext;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 翻译API控制器
 * 
 * 提供翻译相关的RESTful API接口
 * 
 * @author hbl
 * @version 1.0.0
 * @since 2024-01-15
 */
@Slf4j
@RestController
@RequestMapping("/api/translation")
@RequiredArgsConstructor
@Validated
public class TranslationController {
    
    private final TranslationService translationService;
    private final PolishService polishService;
    
    /**
     * 执行文本翻译
     * 
     * @param request 翻译请求
     * @return 翻译结果
     */
    @PostMapping("/translate")
    public TranslationResponse translate(@Valid @RequestBody TranslationRequest request) throws Exception {
        log.info("收到翻译请求: {} -> {}", request.getSourceLanguage(), request.getTargetLanguage());
        
        // 统一以服务端登录态为准填充用户ID（忽略客户端传入的 userId，防止越权扣点）
        Long ctxUserId = UserContext.getUserId();
        if (ctxUserId != null) {
            request.setUserId(ctxUserId);
            log.info("已从用户上下文填充用户ID: {}", ctxUserId);
        } else {
            request.setUserId(null);
            log.warn("用户上下文为空，未能填充用户ID");
        }
        
        return translationService.translate(request);
    }
    
    /**
     * 批量翻译
     * 
     * @param requests 翻译请求列表
     * @return 翻译结果列表
     */
    @PostMapping("/batch-translate")
    public List<TranslationResponse> batchTranslate(@Valid @RequestBody List<TranslationRequest> requests) throws Exception {
        log.info("收到批量翻译请求，数量: {}", requests.size());
        
        // 统一以服务端登录态为准填充用户ID（忽略客户端传入的 userId，防止越权扣点）
        Long ctxUserId = UserContext.getUserId();
        if (ctxUserId != null) {
            for (TranslationRequest req : requests) {
                req.setUserId(ctxUserId);
            }
        } else {
            for (TranslationRequest req : requests) {
                req.setUserId(null);
            }
            log.warn("批量翻译时用户上下文为空，未填充用户ID");
        }
        
        return translationService.batchTranslate(requests);
    }
    
    /**
     * 语言检测
     * 
     * @param text 待检测文本
     * @return 检测结果
     */
    @PostMapping("/detect-language")
    public LanguageDetectionResponse detectLanguage(
            @RequestBody @NotBlank(message = "检测文本不能为空") 
            @Size(max = 1000, message = "检测文本长度不能超过1000字符") String text) throws Exception {
        log.info("收到语言检测请求，文本长度: {}", text.length());
        return translationService.detectLanguage(text);
    }
    
    /**
     * 获取支持的语言列表
     * 
     * @return 支持的语言列表
     */
    @GetMapping("/supported-languages")
    public List<SupportedLanguageResponse> getSupportedLanguages() throws Exception {
        log.info("获取支持的语言列表");
        return translationService.getSupportedLanguages();
    }
    
    /**
     * 获取可用的翻译引擎列表
     * 
     * @return 翻译引擎列表
     */
    @GetMapping("/engines")
    public List<String> getAvailableEngines() throws Exception {
        log.info("获取可用翻译引擎列表");
        return translationService.getAvailableEngines();
    }
    
    /**
     * 检查语言对是否支持
     * 
     * @param sourceLanguage 源语言
     * @param targetLanguage 目标语言
     * @return 是否支持
     */
    @GetMapping("/check-language-pair")
    public LanguagePairSupportResponse checkLanguagePair(
            @RequestParam @NotBlank(message = "源语言不能为空") String sourceLanguage,
            @RequestParam @NotBlank(message = "目标语言不能为空") String targetLanguage) throws Exception {
        log.info("检查语言对支持: {} -> {}", sourceLanguage, targetLanguage);
        boolean supported = translationService.isLanguagePairSupported(sourceLanguage, targetLanguage);
        return LanguagePairSupportResponse.builder()
                .sourceLanguage(sourceLanguage)
                .targetLanguage(targetLanguage)
                .supported(supported)
                .build();
    }

    /**
     * 依据术语库与风格 Prompt 对 MT 结果二次润色
     */
    @PostMapping("/polish")
    public PolishResponse polish(@Valid @RequestBody PolishRequest request) throws Exception {
        log.info("收到后编辑请求: targetLanguage={}, glossary filters: category={}, domain={}",
                request.getTargetLanguage(), request.getCategory(), request.getDomain());
        return polishService.polish(request);
    }
    
    /**
     * 健康检查接口
     * 
     * @return 服务状态
     */
    @GetMapping("/health")
    public HealthResponse health() {
        return HealthResponse.builder()
                .timestamp(System.currentTimeMillis())
                .service("Translation Service")
                .version("1.0.0")
                .build();
    }

    // ==================== 翻译历史（按登录用户隔离） ====================

    /**
     * 当前用户的翻译历史分页查询（可按关键词、语言对、引擎、最近天数筛选）
     */
    @GetMapping("/history")
    public Page<TranslationRecord> history(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "sourceLanguage", required = false) String sourceLanguage,
            @RequestParam(value = "targetLanguage", required = false) String targetLanguage,
            @RequestParam(value = "engine", required = false) String engine,
            @RequestParam(value = "days", required = false) Integer days,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "10") int size) throws Exception {
        Long userId = requireLogin();
        LocalDateTime fromTime = (days != null && days > 0) ? LocalDateTime.now().minusDays(days) : null;
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 50);
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        return translationService.searchHistory(userId, keyword, sourceLanguage, targetLanguage, engine, fromTime, pageable);
    }

    /**
     * 查看单条翻译记录详情（仅限本人记录）
     */
    @GetMapping("/history/{id}")
    public TranslationRecord historyDetail(@PathVariable("id") Long id) throws Exception {
        Long userId = requireLogin();
        return requireOwnedRecord(id, userId);
    }

    /**
     * 删除单条翻译记录（仅限本人记录）
     */
    @DeleteMapping("/history/{id}")
    public Map<String, Object> deleteHistory(@PathVariable("id") Long id) throws Exception {
        Long userId = requireLogin();
        requireOwnedRecord(id, userId);
        boolean deleted = translationService.deleteTranslation(id);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", id);
        result.put("deleted", deleted);
        return result;
    }

    /**
     * 清空当前用户的全部翻译历史
     */
    @DeleteMapping("/history")
    public Map<String, Object> clearHistory() throws Exception {
        Long userId = requireLogin();
        long deleted = translationService.clearHistory(userId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("deleted", deleted);
        return result;
    }

    /**
     * 重新翻译一条历史记录（默认沿用原引擎；原引擎非 QWEN/ALIBABA_CLOUD 时使用 QWEN）
     */
    @PostMapping("/history/{id}/retranslate")
    public TranslationResponse retranslateHistory(
            @PathVariable("id") Long id,
            @RequestParam(value = "engine", required = false) String engine) throws Exception {
        Long userId = requireLogin();
        TranslationRecord original = requireOwnedRecord(id, userId);
        String chosen = engine;
        if (chosen == null || chosen.isBlank()) {
            chosen = original.getTranslationEngine();
        }
        if (chosen == null || chosen.isBlank()
                || !("QWEN".equalsIgnoreCase(chosen) || "ALIBABA_CLOUD".equalsIgnoreCase(chosen))) {
            chosen = "QWEN";
        }
        return translationService.retranslate(id, chosen);
    }

    private Long requireLogin() {
        Long userId = UserContext.getUserId();
        if (userId == null) {
            throw new IllegalArgumentException("未登录，请先登录后再操作");
        }
        return userId;
    }

    private TranslationRecord requireOwnedRecord(Long id, Long userId) throws Exception {
        TranslationRecord record = translationService.getTranslationById(id);
        if (record == null || record.getUserId() == null || !record.getUserId().equals(userId)) {
            throw new IllegalArgumentException("翻译记录不存在");
        }
        return record;
    }
}