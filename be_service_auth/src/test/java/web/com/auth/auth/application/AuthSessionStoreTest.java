package web.com.auth.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import web.com.auth.common.error.BusinessException;
import web.com.auth.common.error.ErrorCode;

@ExtendWith(MockitoExtension.class)
class AuthSessionStoreTest {

    @Mock
    private StringRedisTemplate redis;
    @Mock
    private ValueOperations<String, String> ops;

    private AuthSessionStore store;

    @BeforeEach
    void setUp() {
        when(redis.opsForValue()).thenReturn(ops);
        store = new AuthSessionStore(redis);
    }

    @Test
    void consumeRefresh_lanDau_OK_vaDanhDauDaDung() {
        when(ops.getAndDelete("refresh:j1")).thenReturn("alice");

        assertThat(store.consumeRefresh("j1", Duration.ofMinutes(10))).isEqualTo(AuthSessionStore.ConsumeResult.OK);
        verify(ops).set("refresh_used:j1", "alice", Duration.ofMinutes(10));
    }

    @Test
    void consumeRefresh_dungLai_REUSED() {
        when(ops.getAndDelete("refresh:j1")).thenReturn(null);
        when(redis.hasKey("refresh_used:j1")).thenReturn(true);

        assertThat(store.consumeRefresh("j1", Duration.ofMinutes(10))).isEqualTo(AuthSessionStore.ConsumeResult.REUSED);
    }

    @Test
    void consumeRefresh_daLogoutHoacBiThayThe_REVOKED() {
        when(ops.getAndDelete("refresh:j1")).thenReturn(null);
        when(redis.hasKey("refresh_used:j1")).thenReturn(false);

        assertThat(store.consumeRefresh("j1", Duration.ofMinutes(10))).isEqualTo(AuthSessionStore.ConsumeResult.REVOKED);
    }

    @Test
    void saveRefresh_thuHoiRefreshCuaPhienTruoc() {
        when(ops.getAndSet("user_refresh:alice", "new")).thenReturn("old");

        store.saveRefresh("alice", "new", Duration.ofHours(3));

        verify(redis).delete("refresh:old");
        verify(ops).set("refresh:new", "alice", Duration.ofHours(3));
    }

    @Test
    void revokeUserRefresh_khongCoPhien_khongXoaGi() {
        when(ops.getAndDelete("user_refresh:alice")).thenReturn(null);

        store.revokeUserRefresh("alice");

        verify(redis, never()).delete(anyString());
    }

    @Test
    void redisLoi_tra503() {
        when(ops.getAndDelete("refresh:j1")).thenThrow(new RedisConnectionFailureException("down"));

        assertThatThrownBy(() -> store.consumeRefresh("j1", Duration.ofMinutes(1)))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.SERVICE_UNAVAILABLE);
    }
}
