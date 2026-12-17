package web.com.auth.auth.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Date;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import web.com.auth.common.error.BusinessException;
import web.com.auth.common.error.ErrorCode;
import web.com.auth.config.jwt.JwtAuthentication;
import web.com.auth.user.infrastructure.RoleRepository;
import web.com.auth.user.infrastructure.UserRepository;
import web.com.auth.vendorapproval.application.VendorApprovalService;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtAuthentication jwtService;
    @Mock
    private AuthSessionStore sessionStore;
    @Mock
    private TokenBlacklistService tokenBlacklistService;
    @Mock
    private UserRepository userRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private VendorApprovalService vendorApprovalService;

    @InjectMocks
    private AuthService authService;

    private static Claims claims(String type, long expiresInMs) {
        return Jwts.claims().subject("alice").id("jti-1")
                .add(JwtAuthentication.AUTH_TYPE, type)
                .expiration(new Date(System.currentTimeMillis() + expiresInMs))
                .build();
    }

    private static void assertError(Runnable call, ErrorCode expected) {
        assertThatThrownBy(call::run)
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(expected);
    }

    @Test
    void refresh_dungLaiTokenDaXoayVong_thuHoiCaPhien() {
        when(jwtService.parse("rt")).thenReturn(claims(JwtAuthentication.REFRESH_TOKEN, 60_000));
        when(sessionStore.consumeRefresh(eq("jti-1"), any())).thenReturn(AuthSessionStore.ConsumeResult.REUSED);

        assertError(() -> authService.refresh("rt"), ErrorCode.REFRESH_TOKEN_REUSED);
        verify(sessionStore).revokeUserRefresh("alice");
        verify(tokenBlacklistService).revokeActiveToken("alice");
    }

    @Test
    void refresh_tokenDaLogout_traTokenRevoked() {
        when(jwtService.parse("rt")).thenReturn(claims(JwtAuthentication.REFRESH_TOKEN, 60_000));
        when(sessionStore.consumeRefresh(eq("jti-1"), any())).thenReturn(AuthSessionStore.ConsumeResult.REVOKED);

        assertError(() -> authService.refresh("rt"), ErrorCode.TOKEN_REVOKED);
        verify(userRepository, never()).findByUserName(anyString());
    }

    @Test
    void refresh_tokenHetHan_traRefreshTokenExpired() {
        when(jwtService.parse("rt")).thenThrow(new ExpiredJwtException(null, null, "expired"));

        assertError(() -> authService.refresh("rt"), ErrorCode.REFRESH_TOKEN_EXPIRED);
    }

    @Test
    void refresh_dungAccessToken_traInvalidRefreshToken() {
        when(jwtService.parse("at")).thenReturn(claims(JwtAuthentication.ACCESS_TOKEN, 60_000));

        assertError(() -> authService.refresh("at"), ErrorCode.INVALID_REFRESH_TOKEN);
        verify(sessionStore, never()).consumeRefresh(anyString(), any());
    }

    @Test
    void logout_accessTokenDaHetHan_vanDonPhien() {
        Claims expired = claims(JwtAuthentication.ACCESS_TOKEN, -1_000);
        when(jwtService.parseAllowExpired("at")).thenReturn(expired);

        authService.logout("at", null);

        verify(tokenBlacklistService).blacklist(expired);
        verify(sessionStore).revokeUserRefresh("alice");
        verify(tokenBlacklistService).revokeActiveToken("alice");
    }
}
