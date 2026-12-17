package web.com.auth.auth.application;

import web.com.auth.vendorapproval.application.VendorApprovalService;

import java.time.Duration;
import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import web.com.auth.config.jwt.JwtAuthentication;
import web.com.auth.user.domain.RoleEntity;
import web.com.auth.user.domain.RoleEnum;
import web.com.auth.user.domain.UserEntity;
import web.com.auth.common.error.ErrorCode;
import web.com.auth.common.error.BusinessException;
import web.com.auth.user.api.response.UserDto;
import web.com.auth.user.infrastructure.RoleRepository;
import web.com.auth.user.infrastructure.UserRepository;
import web.com.auth.auth.api.request.AuthRequest;
import web.com.auth.auth.api.response.AuthResponse;

/**
 * Đăng nhập / làm mới / đăng xuất. Phiên chỉ nằm trên Redis ({@link AuthSessionStore},
 * {@link TokenBlacklistService}) và tự hết hạn theo TTL — không lưu token trong DB.
 *
 * <ul>
 *   <li>Mỗi user một phiên: đăng nhập mới thu hồi access + refresh của phiên cũ.</li>
 *   <li>Refresh xoay vòng: refresh token chỉ dùng được một lần; dùng lại token đã xoay
 *       → coi như bị lộ, thu hồi toàn bộ phiên ({@code REFRESH_TOKEN_REUSED}).</li>
 *   <li>Logout: blacklist access token đến khi hết hạn và xoá refresh token.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
@Log4j2
public class AuthService {

    private final PasswordEncoder passwordEncoder;
    private final JwtAuthentication jwtService;
    private final AuthSessionStore sessionStore;
    private final TokenBlacklistService tokenBlacklistService;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final VendorApprovalService vendorApprovalService;

    @Transactional(readOnly = true)
    public AuthResponse login(AuthRequest request) {
        UserEntity user = userRepository.findByUserName(request.getUserName())
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        validPassword(request.getPassword(), user.getPassword());
        // Vendor chưa được duyệt / bị từ chối → không cấp token
        vendorApprovalService.assertCanLogin(user);

        AuthResponse tokens = issueTokens(toDto(user));
        log.info("[Auth] Đăng nhập thành công user={}, phiên cũ (nếu có) đã bị thu hồi", user.getUserName());
        return tokens;
    }

    @Transactional(readOnly = true)
    public AuthResponse refresh(String refreshToken) {
        Claims claims;
        try {
            claims = jwtService.parse(refreshToken);
        } catch (ExpiredJwtException e) {
            throw new BusinessException(ErrorCode.REFRESH_TOKEN_EXPIRED);
        } catch (JwtException | IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }
        if (!JwtAuthentication.REFRESH_TOKEN.equals(claims.get(JwtAuthentication.AUTH_TYPE))) {
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }

        String username = claims.getSubject();
        Duration remaining = Duration.ofMillis(claims.getExpiration().getTime() - System.currentTimeMillis());
        switch (sessionStore.consumeRefresh(claims.getId(), remaining)) {
            case OK -> {
                // tiếp tục cấp token mới
            }
            case REUSED -> {
                log.warn("[Auth] Phát hiện dùng lại refresh token đã xoay vòng của user={}, thu hồi toàn bộ phiên", username);
                sessionStore.revokeUserRefresh(username);
                tokenBlacklistService.revokeActiveToken(username);
                throw new BusinessException(ErrorCode.REFRESH_TOKEN_REUSED);
            }
            case REVOKED -> throw new BusinessException(ErrorCode.TOKEN_REVOKED);
        }

        UserEntity user = userRepository.findByUserName(username)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        vendorApprovalService.assertCanLogin(user);
        return issueTokens(toDto(user));
    }

    /**
     * Thu hồi phiên: access token vào blacklist tới khi hết hạn, xoá refresh token của user.
     * Token đã hết hạn vẫn được chấp nhận để dọn phiên.
     */
    public void logout(String accessToken, String refreshToken) {
        String username = null;
        if (accessToken != null && !accessToken.isBlank()) {
            try {
                Claims access = jwtService.parseAllowExpired(accessToken);
                tokenBlacklistService.blacklist(access);
                username = access.getSubject();
            } catch (JwtException | IllegalArgumentException e) {
                log.warn("[Auth] Logout với access token không hợp lệ, bỏ qua");
            }
        }
        if (username == null && refreshToken != null && !refreshToken.isBlank()) {
            try {
                username = jwtService.parseAllowExpired(refreshToken).getSubject();
            } catch (JwtException | IllegalArgumentException e) {
                log.warn("[Auth] Logout với refresh token không hợp lệ, bỏ qua");
            }
        }
        if (username != null) {
            sessionStore.revokeUserRefresh(username);
            tokenBlacklistService.revokeActiveToken(username);
            log.info("[Auth] Đăng xuất user={}", username);
        }
    }

    @Transactional(readOnly = true)
    public UserDto validateToken(String token) {
        Claims claims;
        try {
            claims = jwtService.parse(token);
        } catch (ExpiredJwtException e) {
            throw new BusinessException(ErrorCode.TOKEN_EXPIRED);
        } catch (JwtException | IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.INVALID_TOKEN);
        }
        if (!JwtAuthentication.ACCESS_TOKEN.equals(claims.get(JwtAuthentication.AUTH_TYPE))) {
            throw new BusinessException(ErrorCode.INVALID_TOKEN);
        }
        if (tokenBlacklistService.isBlacklisted(claims.getId())) {
            throw new BusinessException(ErrorCode.TOKEN_REVOKED);
        }
        UserEntity user = userRepository.findByUserName(claims.getSubject())
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        return toDto(user);
    }

    private AuthResponse issueTokens(UserDto user) {
        String access = jwtService.generateAccessToken(user);
        String refresh = jwtService.generateRefreshToken(user);

        // Access mới thay access cũ (cũ vào blacklist), refresh mới thay refresh cũ
        tokenBlacklistService.registerActiveToken(user.getUserName(),
                jwtService.parse(access).getId(), Duration.ofMillis(jwtService.getAccessExp()));
        sessionStore.saveRefresh(user.getUserName(),
                jwtService.parse(refresh).getId(), Duration.ofMillis(jwtService.getRefreshExp()));
        return new AuthResponse(access, refresh);
    }

    private UserDto toDto(UserEntity user) {
        List<RoleEnum> roles = roleRepository.findByUserId(user.getId()).stream()
                .map(RoleEntity::getRoleEnum)
                .toList();
        return UserDto.from(user, roles);
    }

    private void validPassword(String password, String passwordRaw) {
        if (!passwordEncoder.matches(password, passwordRaw)) {
            throw new BusinessException(ErrorCode.INVALID_PASSWORD);
        }
    }
}
