package com.service.order.messaging.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Thanh toán thất bại → product hoàn kho theo reservation của đơn.
 * Topic: {@code order.payment.failed}.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentFailedEvent {

    private Long orderId;
    private Long userId;
    /** Mã lý do, ví dụ PAYMENT_DECLINED */
    private String reasonCode;
}
