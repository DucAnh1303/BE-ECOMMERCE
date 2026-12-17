package com.service.order.messaging.event;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Product giữ hàng thành công (copy từ product). Topic: {@code order.stock.reserved}.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class StockReservedEvent {

    private String eventId;
    private Instant occurredAt;
    private Long orderId;
    private Long userId;
}
