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
 * 解析API（POST /api/analyses）だけを守る簡易保護。
 *
 * <ul>
 *   <li>環境変数 APP_KEY が設定されている場合のみ X-App-Key ヘッダー必須（不一致は401）。
 *       未設定なら認証なしで通す（ローカル開発を壊さない）</li>
 *   <li>IP単位で1日あたり ANALYSIS_DAILY_LIMIT 回（既定20）まで。超過は429</li>
 * </ul>
 *
 * ログインなしMVPのため、公開URLを知らない人と無制限利用を防ぐのが目的。
 * 本格的な認証はログイン機能を足すときに置き換える。
 */
@Component
public class AnalysisProtectionFilter extends OncePerRequestFilter {

    private final String appKey;
    private final DailyRateLimiter rateLimiter;

    public AnalysisProtectionFilter(
            @Value("${app.security.app-key:}") String appKey,
            @Value("${app.analysis.daily-limit:20}") int dailyLimit) {
        this.appKey = appKey;
        this.rateLimiter = new DailyRateLimiter(dailyLimit);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !("POST".equals(request.getMethod())
                && "/api/analyses".equals(request.getRequestURI()));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        if (appKey != null && !appKey.isBlank() && !keyMatches(request.getHeader("X-App-Key"))) {
            reject(response, HttpStatus.UNAUTHORIZED, "X-App-Keyが正しくありません");
            return;
        }
        if (!rateLimiter.tryAcquire(clientIp(request))) {
            reject(response, HttpStatus.TOO_MANY_REQUESTS, "本日の解析回数の上限に達しました");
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
