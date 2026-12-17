package com.service.product.stock.domain;

/**
 * Trạng thái giữ hàng của một đơn.
 *
 * <pre>
 * (order.created) ──đủ hàng──▶ RESERVED ──payment.success──▶ CONFIRMED
 *        │                        ├──cancelled/payment.failed/expired──▶ RELEASED
 *        │                        └──quá expiresAt (sweeper)──▶ EXPIRED (+ order.stock.released)
 *        └──thiếu hàng/giá đổi──▶ FAILED
 * (release đến trước order.created) ──▶ REJECTED: order.created đến sau sẽ bị bỏ qua
 * </pre>
 */
public enum StockReservationStatus {
    RESERVED,
    CONFIRMED,
    RELEASED,
    EXPIRED,
    FAILED,
    REJECTED
}
