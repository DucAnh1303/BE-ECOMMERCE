package com.service.order.messaging.event;

import java.time.Instant;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Product không giữ được hàng (copy từ product). Topic: {@code order.stock.failed}.
 * {@code reasonCode}: OUT_OF_STOCK, PRODUCT_NOT_FOUND, PRICE_CHANGED, INVALID_ORDER.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class StockFailedEvent {

    private String eventId;
    private Instant occurredAt;
    private Long orderId;
    private Long userId;
    private String reasonCode;
    /** Tham số cho thông báo, ví dụ productId, requested, available, currentPrice */
    private Map<String, Object> reasonParams;
}
