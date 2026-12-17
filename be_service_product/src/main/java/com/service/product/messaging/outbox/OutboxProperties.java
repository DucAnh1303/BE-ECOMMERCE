package com.service.product.messaging.outbox;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

import lombok.Getter;
import lombok.Setter;

/**
 * Cấu hình outbox ({@code app.outbox.*}).
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "app.outbox")
public class OutboxProperties {

    /** Số event tối đa gửi trong một lần quét */
    private int batchSize = 100;

    /** Số lần gửi lỗi tối đa trước khi chuyển FAILED */
    private int maxAttempts = 10;

    /** Thời gian chờ Kafka xác nhận một message */
    private Duration sendTimeout = Duration.ofSeconds(10);

    /** Giữ bản ghi SENT bao lâu trước khi dọn */
    private Duration retention = Duration.ofDays(7);
}
