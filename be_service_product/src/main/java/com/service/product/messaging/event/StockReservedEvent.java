package com.service.product.messaging.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Giữ hàng thành công. Topic: {@code order.stock.reserved}.
 * {@code eventId}/{@code occurredAt} do outbox gắn.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StockReservedEvent {

    private Long orderId;
    private Long userId;
    private Long totalAmount;
}
