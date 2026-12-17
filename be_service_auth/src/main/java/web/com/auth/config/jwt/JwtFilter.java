package web.com.auth.config.jwt;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import web.com.auth.common.error.ErrorCode;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.AuthenticatedPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import web.com.auth.auth.application.CustomUserDetailsService;
import web.com.auth.auth.application.TokenBlacklistService;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class JwtFilter extends OncePerRequestFilter {

    /** Mã lỗi token để {@link JwtAuthErrorEntryPoint} trả về khi endpoint cần đăng nhập */
    public static final String AUTH_ERROR_ATTRIBUTE = "auth.error";

    private final JwtAuthentication jwtService;
    private final static String AUTHORIZATION_HEADER = "Authorization";
    private final static String BEARER = "bearer ";
    private final CustomUserDetailsService userDetailsService;
    private final TokenBlacklistService tokenBlacklistService;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain)
            throws ServletException, IOException {

        String authHeader = request.getHeader(AUTHORIZATION_HEADER);

        if (authHeader != null && authHeader.toLowerCase().startsWith(BEARER)) {
            String token = authHeader.substring(7).trim();
            try {
                Claims claims = jwtService.parse(token);
                if (!JwtAuthentication.ACCESS_TOKEN.equals(claims.get(JwtAuthentication.AUTH_TYPE))) {
                    request.setAttribute(AUTH_ERROR_ATTRIBUTE, ErrorCode.INVALID_TOKEN);
                } else if (tokenBlacklistService.isBlacklisted(claims.getId())) {
                    request.setAttribute(AUTH_ERROR_ATTRIBUTE, ErrorCode.TOKEN_REVOKED);
                } else {
                    UserDetails userDetails = userDetailsService.loadUserByUsername(claims.getSubject());
                    UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
                    auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
            } catch (ExpiredJwtException e) {
                request.setAttribute(AUTH_ERROR_ATTRIBUTE, ErrorCode.TOKEN_EXPIRED);
            } catch (JwtException | IllegalArgumentException e) {
                request.setAttribute(AUTH_ERROR_ATTRIBUTE, ErrorCode.INVALID_TOKEN);
            }
        }

        filterChain.doFilter(request, response);
    }
}
