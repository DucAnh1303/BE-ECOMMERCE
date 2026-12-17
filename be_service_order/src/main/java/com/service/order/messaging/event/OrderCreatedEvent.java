package com.service.order.messaging.event;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Đơn hàng vừa tạo → product giữ hàng. Topic: {@code order.created}.
 * {@code eventId}/{@code occurredAt} do outbox gắn khi ghi event.
 * {@code unitPrice} là giá user nhìn thấy lúc đặt; product so lại với giá hiện tại.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderCreatedEvent {

    private Long orderId;
    private Long userId;
    private String userName;
    private List<OrderItemEvent> items;
    private Long totalAmount;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrderItemEvent {
        private Long productId;
        private String productName;
        private Integer quantity;
        private Long unitPrice;
    }
}
