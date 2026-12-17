package com.service.product.config.security;

import java.io.IOException;
import java.time.Instant;

import org.springframework.context.MessageSource;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.LocaleResolver;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.service.product.common.error.ErrorCode;
import com.service.product.common.error.ErrorResponse;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

/**
 * 401 {@code UNAUTHORIZED} dạng {@link ErrorResponse} khi request không có token.
 * Token sai/hết hạn/bị thu hồi đã được {@link JwtAuthenticationFilter} trả lỗi cụ thể trước đó.
 */
@Component
@RequiredArgsConstructor
public class JsonAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final MessageSource messageSource;
    private final LocaleResolver localeResolver;
    private final ObjectMapper objectMapper;

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        ErrorCode code = ErrorCode.UNAUTHORIZED;
        response.setStatus(code.getHttpStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), ErrorResponse.builder()
                .timestamp(Instant.now())
                .status(code.getHttpStatus().value())
                .error(code.name())
                .message(messageSource.getMessage(code.getMessageKey(), null, code.getMessageKey(),
                        localeResolver.resolveLocale(request)))
                .build());
    }
}
