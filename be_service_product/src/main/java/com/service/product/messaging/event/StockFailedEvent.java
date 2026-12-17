package com.service.product.messaging.event;

import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Giữ hàng thất bại. Topic: {@code order.stock.failed}.
 * {@code reasonCode}: OUT_OF_STOCK, PRODUCT_NOT_FOUND, PRICE_CHANGED, INVALID_ORDER.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StockFailedEvent {

    private Long orderId;
    private Long userId;
    private String reasonCode;
    /** Ví dụ {"productId": 5, "requested": 3, "available": 1} hoặc {"productId": 5, "currentPrice": 120000} */
    private Map<String, Object> reasonParams;
}
