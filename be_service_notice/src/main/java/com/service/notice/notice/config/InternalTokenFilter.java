package com.service.notice.notice.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;

/**
 * Bảo vệ REST nội bộ {@code /internal/notice/**}: bắt buộc header {@code X-Internal-Token}
 * trùng với {@code app.internal.token} (env INTERNAL_API_TOKEN). Gateway không route các
 * path này; filter chặn trường hợp gọi thẳng port của notice.
 */
@Slf4j
@Configuration
public class InternalTokenFilter {

    public static final String HEADER = "X-Internal-Token";

    @Bean
    public FilterRegistrationBean<OncePerRequestFilter> internalTokenFilterRegistration(
            @Value("${app.internal.token}") String expectedToken) {
        if (expectedToken == null || expectedToken.isBlank()) {
            throw new IllegalStateException("Thiếu cấu hình app.internal.token (env INTERNAL_API_TOKEN)");
        }
        byte[] expected = expectedToken.getBytes(StandardCharsets.UTF_8);

        OncePerRequestFilter filter = new OncePerRequestFilter() {
            @Override
            protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                            FilterChain chain) throws ServletException, IOException {
                String provided = request.getHeader(HEADER);
                if (provided == null || !MessageDigest.isEqual(expected, provided.getBytes(StandardCharsets.UTF_8))) {
                    log.warn("[Internal] Từ chối {} {}: thiếu hoặc sai {}", request.getMethod(), request.getRequestURI(), HEADER);
                    response.setStatus(HttpStatus.UNAUTHORIZED.value());
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                    response.getWriter().write("{\"timestamp\":\"" + Instant.now()
                            + "\",\"status\":401,\"error\":\"UNAUTHORIZED\",\"message\":\"Thiếu hoặc sai internal token\"}");
                    return;
                }
                chain.doFilter(request, response);
            }
        };

        FilterRegistrationBean<OncePerRequestFilter> registration = new FilterRegistrationBean<>(filter);
        registration.addUrlPatterns("/internal/*");
        registration.setName("internalTokenFilter");
        registration.setOrder(0);
        return registration;
    }
}
