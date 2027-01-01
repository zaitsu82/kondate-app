package com.tomoyuki.kondate_app.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * ログインなしMVPの最小構成。/health、解析API、Swagger UI は認証なしで通し、
 * それ以外は認証必須のまま閉じておく。
 * API保護は簡易キー（X-App-Key）と回数制限（AnalysisProtectionFilter）で行う。
 */
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                // /error も開ける。閉じていると例外時のエラーディスパッチが認証で弾かれ、
                // 本来のエラー（400/415/502等）が403に化けて原因が見えなくなる
                .requestMatchers("/", "/index.html", "/health", "/api/analyses", "/api/analyses/weekly",
                        "/api/ingredients/extract", "/error",
                        "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**")
                    .permitAll()
                .anyRequest().authenticated());
        return http.build();
    }
}
