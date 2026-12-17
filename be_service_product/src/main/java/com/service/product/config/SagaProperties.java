package com.service.product.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

import lombok.Getter;
import lombok.Setter;

/**
 * Thời hạn giữ hàng phía product ({@code app.saga.*}). {@code reservation-ttl} phải
 * khớp với order; product chỉ tự thu hồi sau {@code reservation-ttl + release-grace}
 * để order (nguồn sự thật) luôn hết hạn trước.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "app.saga")
public class SagaProperties {

    private Duration reservationTtl = Duration.ofMinutes(15);

    private Duration releaseGrace = Duration.ofMinutes(5);

    private int sweepBatchSize = 100;
}
