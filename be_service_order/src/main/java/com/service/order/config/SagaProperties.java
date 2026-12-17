package com.service.order.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

import lombok.Getter;
import lombok.Setter;

/**
 * Thời hạn của saga đặt hàng ({@code app.saga.*}).
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "app.saga")
public class SagaProperties {

    /** Thời gian giữ hàng chờ thanh toán, tính từ lúc nhận order.stock.reserved */
    private Duration reservationTtl = Duration.ofMinutes(15);

    /** Thời gian tối đa chờ product phản hồi giữ hàng cho đơn PENDING */
    private Duration pendingTimeout = Duration.ofMinutes(5);

    /** Số đơn tối đa xử lý trong một lần quét hết hạn */
    private int sweepBatchSize = 100;
}
