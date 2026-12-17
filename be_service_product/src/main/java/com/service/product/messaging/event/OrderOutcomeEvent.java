package com.service.product.messaging.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Các event kết thúc đơn mà product chỉ cần orderId để xử lý theo reservation:
 * {@code order.payment.success} (chốt), {@code order.payment.failed},
 * {@code order.cancelled}, {@code order.expired} (hoàn kho).
 * Bản copy rút gọn của PaymentSuccessEvent / PaymentFailedEvent / OrderCancelledEvent /
 * OrderExpiredEvent bên order; field lạ được bỏ qua.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class OrderOutcomeEvent {

    private String eventId;
    private Long orderId;
    private Long userId;
    private String reasonCode;
}
