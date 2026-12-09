package com.tomoyuki.kondate_app.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * W2時点の最小構成。/health と Swagger UI だけ認証なしで通し、それ以外は認証必須。
 * JWT発行・検証の実装はW3以降でここに足す。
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
                .requestMatchers("/health", "/swagger-ui.html", "/swagger-ui/**",
                        "/v3/api-docs/**")
                    .permitAll()
                .anyRequest().authenticated());
        return http.build();
    }
}
