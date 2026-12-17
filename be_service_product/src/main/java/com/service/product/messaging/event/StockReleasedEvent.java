package com.service.product.messaging.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Product tự thu hồi hàng đã giữ do quá hạn (đơn không được thanh toán/huỷ kịp).
 * Topic: {@code order.stock.released}. {@code reasonCode}: RESERVATION_EXPIRED.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StockReleasedEvent {

    private Long orderId;
    private Long userId;
    private String reasonCode;
}
