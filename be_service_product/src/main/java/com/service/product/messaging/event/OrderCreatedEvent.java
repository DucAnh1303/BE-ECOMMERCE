package com.service.product.messaging.event;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Event nhận từ order khi đơn được tạo (copy từ order). Topic: {@code order.created}.
 * {@code unitPrice} là giá user nhìn thấy; product so với giá hiện tại trước khi giữ hàng.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class OrderCreatedEvent {

    private String eventId;
    private Long orderId;
    private Long userId;
    private List<OrderItemEvent> items;
    private Long totalAmount;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class OrderItemEvent {
        private Long productId;
        private String productName;
        private Integer quantity;
        private Long unitPrice;
    }
}
