package com.service.order.messaging.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Đơn hết hạn (giữ hàng quá lâu chưa thanh toán, hoặc chờ product quá lâu)
 * → product hoàn kho / ghi REJECTED. Topic: {@code order.expired}.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderExpiredEvent {

    private Long orderId;
    private Long userId;
    /** RESERVATION_EXPIRED hoặc STOCK_TIMEOUT */
    private String reasonCode;
}
