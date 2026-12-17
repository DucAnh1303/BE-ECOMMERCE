package com.service.order.messaging.event;

import java.time.Instant;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Thanh toán thành công → product chốt reservation (CONFIRMED), notice báo user.
 * Topic: {@code order.payment.success}.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentSuccessEvent {

    private Long orderId;
    private Long userId;
    private Long totalAmount;
    private Long paidAmount;
    private String paymentMethod;
    private Instant paidAt;
}
