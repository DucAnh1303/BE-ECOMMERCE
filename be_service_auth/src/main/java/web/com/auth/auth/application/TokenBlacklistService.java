package web.com.auth.auth.application;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import web.com.auth.common.error.ErrorCode;
import web.com.auth.common.error.BusinessException;

/**
 * Thu hồi Access Token bằng Redis.
 *
 * <p>Access token bị thu hồi (logout, đăng nhập phiên mới, phát hiện tái sử dụng refresh)
 * được ghi {@code blacklist:<jti>} với TTL bằng đúng thời gian còn lại của token: hết hạn
 * thì Redis tự xoá, không cần job dọn. Product/order/notice đọc cùng key này.</p>
 *
 * <p>Ghi (thu hồi) lỗi Redis → 503 để FE biết thao tác chưa thành công. Đọc (kiểm tra)
 * lỗi Redis → cho qua (ưu tiên khả dụng, token vẫn được verify chữ ký và hạn).</p>
 */
@Log4j2
@Service
@RequiredArgsConstructor
public class TokenBlacklistService {

    private static final String BLACKLIST_PREFIX = "blacklist:";
    private static final String ACTIVE_TOKEN_PREFIX = "active_token:";

    private final StringRedisTemplate redisTemplate;

    /**
     * Đăng ký access token mới là phiên hiện tại của user; access token cũ (nếu còn hạn)
     * bị đưa vào blacklist → mỗi user chỉ có một phiên.
     */
    public void registerActiveToken(String username, String newJti, Duration ttl) {
        if (username == null || username.isBlank() || newJti == null || ttl.isNegative() || ttl.isZero()) {
            return;
        }
        write(() -> {
            String activeKey = ACTIVE_TOKEN_PREFIX + username;
            revokeActiveAccess(activeKey, newJti);
            redisTemplate.opsForValue().set(activeKey, newJti, ttl);
        });
    }

    /** Thu hồi access token đang hoạt động của user (logout / tái sử dụng refresh). */
    public void revokeActiveToken(String username) {
        if (username == null || username.isBlank()) {
            return;
        }
        write(() -> {
            String activeKey = ACTIVE_TOKEN_PREFIX + username;
            revokeActiveAccess(activeKey, null);
            redisTemplate.delete(activeKey);
        });
    }

    /** Đưa một access token cụ thể (đã parse) vào blacklist đến khi nó hết hạn. */
    public void blacklist(Claims claims) {
        long ttlMillis = claims.getExpiration().getTime() - System.currentTimeMillis();
        if (ttlMillis <= 0) {
            return;
        }
        write(() -> redisTemplate.opsForValue().set(BLACKLIST_PREFIX + claims.getId(), "revoked", Duration.ofMillis(ttlMillis)));
        log.info("[Auth] Access token bị thu hồi jti={}, TTL={}ms", claims.getId(), ttlMillis);
    }

    /** Kiểm tra jti có bị thu hồi. Redis lỗi → coi như chưa thu hồi (fail-open). */
    public boolean isBlacklisted(String jti) {
        if (jti == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(BLACKLIST_PREFIX + jti));
        } catch (DataAccessException e) {
            log.error("[Auth] Redis không khả dụng khi kiểm tra blacklist, cho qua: {}", e.getMessage());
            return false;
        }
    }

    private void revokeActiveAccess(String activeKey, String exceptJti) {
        String oldJti = redisTemplate.opsForValue().get(activeKey);
        if (oldJti == null || oldJti.isBlank() || oldJti.equals(exceptJti)) {
            return;
        }
        Long remaining = redisTemplate.getExpire(activeKey, TimeUnit.MILLISECONDS);
        if (remaining != null && remaining > 0) {
            redisTemplate.opsForValue().set(BLACKLIST_PREFIX + oldJti, "revoked", Duration.ofMillis(remaining));
            log.info("[Auth] Thu hồi access token cũ jti={} của user '{}', TTL={}ms", oldJti, activeKey.substring(ACTIVE_TOKEN_PREFIX.length()), remaining);
        }
    }

    private void write(Runnable action) {
        try {
            action.run();
        } catch (DataAccessException e) {
            log.error("[Auth] Redis không khả dụng khi thu hồi token: {}", e.getMessage());
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
        }
    }
}
