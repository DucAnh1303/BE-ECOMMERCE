package com.service.order.messaging.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * User huỷ đơn → product hoàn kho (hoặc ghi REJECTED nếu chưa giữ hàng).
 * Topic: {@code order.cancelled}.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderCancelledEvent {

    private Long orderId;
    private Long userId;
    /** Mã lý do, ví dụ CANCELLED_BY_USER */
    private String reasonCode;
}
