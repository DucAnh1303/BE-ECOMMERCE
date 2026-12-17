package com.service.order.messaging.event;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Product tự thu hồi hàng đã giữ do quá hạn (copy từ product).
 * Topic: {@code order.stock.released}. {@code reasonCode}: RESERVATION_EXPIRED.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class StockReleasedEvent {

    private String eventId;
    private Instant occurredAt;
    private Long orderId;
    private Long userId;
    private String reasonCode;
}
