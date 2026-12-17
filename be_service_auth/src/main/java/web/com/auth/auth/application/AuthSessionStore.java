package web.com.auth.auth.application;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import web.com.auth.common.error.ErrorCode;
import web.com.auth.common.error.BusinessException;

/**
 * Phiên đăng nhập lưu hoàn toàn trên Redis, tự hết hạn theo TTL (không lưu DB).
 *
 * <pre>
 * refresh:&lt;jti&gt;          = username   TTL = thời gian còn lại của refresh token
 * refresh_used:&lt;jti&gt;     = username   refresh đã xoay vòng; dùng lại = bị lộ token
 * user_refresh:&lt;username&gt; = jti        refresh token hiện tại của user (1 phiên / user)
 * active_token:&lt;username&gt; = jti        access token hiện tại (xem TokenBlacklistService)
 * blacklist:&lt;jti&gt;        = revoked    access token đã thu hồi, các service khác cùng đọc
 * </pre>
 *
 * Lỗi Redis ở login/refresh/logout → 503 SERVICE_UNAVAILABLE (không cấp token khi không lưu được phiên).
 */
@Log4j2
@Service
@RequiredArgsConstructor
public class AuthSessionStore {

    private static final String REFRESH_PREFIX = "refresh:";
    private static final String REFRESH_USED_PREFIX = "refresh_used:";
    private static final String USER_REFRESH_PREFIX = "user_refresh:";

    private final StringRedisTemplate redis;

    /** Kết quả khi tiêu thụ một refresh token. */
    public enum ConsumeResult {
        /** Hợp lệ, đã xoá để không dùng lại được */
        OK,
        /** Đã được dùng để refresh trước đó → nghi lộ token */
        REUSED,
        /** Không còn trong Redis: đã logout hoặc bị phiên đăng nhập mới thay thế */
        REVOKED
    }

    /** Lưu refresh token mới làm phiên hiện tại của user, thu hồi refresh cũ (nếu có). */
    public void saveRefresh(String username, String jti, Duration ttl) {
        if (ttl.isNegative() || ttl.isZero()) {
            return;
        }
        run(() -> {
            String oldJti = redis.opsForValue().getAndSet(USER_REFRESH_PREFIX + username, jti);
            if (oldJti != null && !oldJti.equals(jti)) {
                redis.delete(REFRESH_PREFIX + oldJti);
            }
            redis.expire(USER_REFRESH_PREFIX + username, ttl);
            redis.opsForValue().set(REFRESH_PREFIX + jti, username, ttl);
        });
    }

    /**
     * Tiêu thụ refresh token một lần duy nhất (GETDEL nguyên tử: hai request refresh
     * đồng thời chỉ một cái thắng).
     */
    public ConsumeResult consumeRefresh(String jti, Duration remaining) {
        return call(() -> {
            String owner = redis.opsForValue().getAndDelete(REFRESH_PREFIX + jti);
            if (owner != null) {
                if (remaining.compareTo(Duration.ZERO) > 0) {
                    redis.opsForValue().set(REFRESH_USED_PREFIX + jti, owner, remaining);
                }
                return ConsumeResult.OK;
            }
            return Boolean.TRUE.equals(redis.hasKey(REFRESH_USED_PREFIX + jti))
                    ? ConsumeResult.REUSED
                    : ConsumeResult.REVOKED;
        });
    }

    /** Thu hồi refresh token hiện tại của user (logout, phát hiện tái sử dụng). */
    public void revokeUserRefresh(String username) {
        run(() -> {
            String jti = redis.opsForValue().getAndDelete(USER_REFRESH_PREFIX + username);
            if (jti != null) {
                redis.delete(REFRESH_PREFIX + jti);
            }
        });
    }

    /** Thời gian sống còn lại (ms) của key, -1 nếu không có. */
    public long remainingMillis(String key) {
        Long ttl = call(() -> redis.getExpire(key, TimeUnit.MILLISECONDS));
        return ttl == null ? -1 : ttl;
    }

    private void run(Runnable action) {
        call(() -> {
            action.run();
            return null;
        });
    }

    private <T> T call(java.util.function.Supplier<T> action) {
        try {
            return action.get();
        } catch (DataAccessException e) {
            log.error("[Auth] Redis không khả dụng khi xử lý phiên đăng nhập: {}", e.getMessage());
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
        }
    }
}
