package com.tomoyuki.kondate_app.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 解析API（POST /api/analyses、1週間献立 POST /api/analyses/weekly）と
 * 材料抽出API（POST /api/ingredients/extract）を守る簡易保護。
 * 1週間献立は写真解析と同じ枠（ANALYSIS_DAILY_LIMIT）で数える。
 *
 * <ul>
 *   <li>環境変数 APP_KEY が設定されている場合のみ X-App-Key ヘッダー必須（不一致は401）。
 *       未設定なら認証なしで通す（ローカル開発を壊さない）</li>
 *   <li>IP単位で1日あたり、写真解析は ANALYSIS_DAILY_LIMIT 回（既定20）まで。
 *       材料抽出はテキストのみで軽いため別枠で INGREDIENT_EXTRACT_DAILY_LIMIT 回（既定50）まで。
 *       どちらも超過は429で、材料抽出は写真解析の上限には数えない</li>
 * </ul>
 *
 * ログインなしMVPのため、公開URLを知らない人と無制限利用を防ぐのが目的。
 * 本格的な認証はログイン機能を足すときに置き換える。
 */
@Component
public class AnalysisProtectionFilter extends OncePerRequestFilter {

    private final String appKey;
    private final DailyRateLimiter analysisRateLimiter;
    private final DailyRateLimiter ingredientExtractRateLimiter;

    public AnalysisProtectionFilter(
            @Value("${app.security.app-key:}") String appKey,
            @Value("${app.analysis.daily-limit:20}") int dailyLimit,
            @Value("${app.ingredients.daily-limit:50}") int ingredientExtractDailyLimit) {
        this.appKey = appKey;
        this.analysisRateLimiter = new DailyRateLimiter(dailyLimit);
        this.ingredientExtractRateLimiter = new DailyRateLimiter(ingredientExtractDailyLimit);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !("POST".equals(request.getMethod())
                && ("/api/analyses".equals(request.getRequestURI())
                        || "/api/analyses/weekly".equals(request.getRequestURI())
                        || "/api/ingredients/extract".equals(request.getRequestURI())));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        if (appKey != null && !appKey.isBlank() && !keyMatches(request.getHeader("X-App-Key"))) {
            reject(response, HttpStatus.UNAUTHORIZED, "X-App-Keyが正しくありません");
            return;
        }
        boolean ingredientExtract = "/api/ingredients/extract".equals(request.getRequestURI());
        DailyRateLimiter rateLimiter =
                ingredientExtract ? ingredientExtractRateLimiter : analysisRateLimiter;
        if (!rateLimiter.tryAcquire(clientIp(request))) {
            reject(response, HttpStatus.TOO_MANY_REQUESTS, ingredientExtract
                    ? "本日の材料抽出回数の上限に達しました"
                    : "本日の解析回数の上限に達しました");
            return;
        }
        filterChain.doFilter(request, response);
    }

    private boolean keyMatches(String provided) {
        if (provided == null) {
            return false;
        }
        return MessageDigest.isEqual(
                appKey.getBytes(StandardCharsets.UTF_8),
                provided.getBytes(StandardCharsets.UTF_8));
    }

    /** App Runner等のプロキシ配下では X-Forwarded-For の先頭が実IP。 */
    private String clientIp(HttpServletRequest request) {
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            return forwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private void reject(HttpServletResponse response, HttpStatus status, String message)
            throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"error\":\"" + message + "\"}");
    }
}
