package com.chineselearning.common;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;

@Configuration(proxyBeanMethods = false)
class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) {
        return http
            .cors(cors -> cors.configurationSource(request -> new CorsConfiguration()))
            .authorizeHttpRequests(requests -> requests
                .requestMatchers(HttpMethod.GET,
                    "/actuator/health", "/api/v1/session", "/api/v1/levels",
                    "/api/v1/levels/{id}/lessons", "/api/v1/lessons/{id}",
                    "/api/v1/lessons/{id}/items").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/attempts/active", "/api/v1/attempts/{id}",
                    "/api/v1/attempts/{id}/questions/{questionId}", "/api/v1/attempts/{id}/result").permitAll()
                .requestMatchers(HttpMethod.PUT, "/api/v1/attempts/{id}/answers/{questionId}",
                    "/api/v1/attempts/{id}/progress").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/attempts/preview", "/api/v1/attempts",
                    "/api/v1/attempts/{id}/answers/{questionId}/confirm",
                    "/api/v1/attempts/{id}/submit", "/api/v1/attempts/{id}/cancel",
                    "/api/v1/attempts/{id}/retry").permitAll()
                .anyRequest().denyAll())
            .build();
    }
}
