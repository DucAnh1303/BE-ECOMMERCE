package com.service.product.config.security;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Xác thực JWT RS256 tại chỗ bằng public key (cache từ JWKS của AUTH-SERVICE).
 * Không còn gọi Feign /api/v1/auth/validate cho mỗi request → không nghẽn ở AUTH-SERVICE.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER = "Bearer ";

    private final JwtTokenVerifier tokenVerifier;
    private final TokenBlacklistChecker blacklistChecker;

    @Override
    protected void doFilterInternal(HttpServletRequest request, @NonNull HttpServletResponse response, @NonNull FilterChain filterChain)
            throws ServletException, IOException {

        final String authHeader = request.getHeader("Authorization");

        if (authHeader == null || !authHeader.startsWith(BEARER)) {
            filterChain.doFilter(UserHeaderRequestWrapper.anonymous(request), response);
            return;
        }

        String token = authHeader.substring(BEARER.length()).trim();
        if (token.startsWith("\"") && token.endsWith("\"") && token.length() > 1) {
            token = token.substring(1, token.length() - 1).trim();
        }

        JwtTokenVerifier.AuthUser user = null;
        try {
            user = tokenVerifier.verify(token);
            if (user != null && blacklistChecker.isRevoked(user.jti())) {
                log.warn("JWT is blacklisted (jti={}) for user {}", user.jti(), user.userName());
                sendUnauthorized(response, "TOKEN_REVOKED", "Phiên đăng nhập đã bị thu hồi, vui lòng đăng nhập lại");
                return;
            }
        } catch (io.jsonwebtoken.ExpiredJwtException e) {
            log.debug("JWT hết hạn: {}", e.getMessage());
            sendUnauthorized(response, "TOKEN_EXPIRED", "Phiên đăng nhập đã hết hạn");
            return;
        } catch (JwtException | IllegalArgumentException e) {
            log.warn("JWT verification failed: {}", e.getMessage());
            sendUnauthorized(response, "INVALID_TOKEN", "Token không hợp lệ");
            return;
        }

        if (user == null || user.userName() == null) {
            sendUnauthorized(response, "INVALID_TOKEN", "Token không hợp lệ");
            return;
        }

        List<SimpleGrantedAuthority> authorities = user.roles().stream()
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                .toList();
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(user.userName(), null, authorities);
        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(authentication);
        log.debug("Authenticated user: {} (id={}) with roles: {}", user.userName(), user.userId(), user.roles());

        filterChain.doFilter(
                UserHeaderRequestWrapper.authenticated(request, user.userId(), user.userName(), user.roles()),
                response);
    }

    /**
     * 401 theo cấu trúc ErrorResponse. {@code error}: TOKEN_EXPIRED (FE tự refresh rồi gửi lại),
     * TOKEN_REVOKED / INVALID_TOKEN (FE đăng xuất). Không trả message gốc của exception.
     */
    private void sendUnauthorized(HttpServletResponse response, String code, String message) throws IOException {
        SecurityContextHolder.clearContext();
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(String.format(
                "{\"timestamp\":\"%s\",\"status\":401,\"error\":\"%s\",\"message\":\"%s\"}",
                java.time.Instant.now(), code, message));
        response.getWriter().flush();
    }
}
