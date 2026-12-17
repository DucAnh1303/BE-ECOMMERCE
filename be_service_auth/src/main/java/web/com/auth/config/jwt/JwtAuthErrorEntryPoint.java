package web.com.auth.config.jwt;

import java.io.IOException;
import java.time.Instant;

import org.springframework.context.MessageSource;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.LocaleResolver;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import web.com.auth.common.error.ErrorCode;
import web.com.auth.common.error.ErrorResponse;

/**
 * Trả 401 dạng {@link ErrorResponse} khi request cần đăng nhập nhưng token thiếu/sai.
 * Mã lỗi lấy từ {@link JwtFilter#AUTH_ERROR_ATTRIBUTE} ({@code TOKEN_EXPIRED},
 * {@code TOKEN_REVOKED}, {@code INVALID_TOKEN}); không có thì {@code UNAUTHORIZED}.
 */
@Component
@RequiredArgsConstructor
public class JwtAuthErrorEntryPoint implements AuthenticationEntryPoint {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private final MessageSource messageSource;
    private final LocaleResolver localeResolver;

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        Object attr = request.getAttribute(JwtFilter.AUTH_ERROR_ATTRIBUTE);
        ErrorCode code = attr instanceof ErrorCode c ? c : ErrorCode.UNAUTHORIZED;
        String message = messageSource.getMessage(code.getMessageKey(), null, code.getMessageKey(),
                localeResolver.resolveLocale(request));

        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        MAPPER.writeValue(response.getWriter(), ErrorResponse.builder()
                .timestamp(Instant.now())
                .status(HttpServletResponse.SC_UNAUTHORIZED)
                .error(code.name())
                .message(message)
                .build());
    }
}
