package com.service.order.order.domain;

/**
 * Trạng thái đơn hàng trong saga.
 *
 * <pre>
 * PENDING ──stock.reserved──▶ STOCK_RESERVED ──pay (COD/mock)──▶ COMPLETED
 *    │                            │   └──pay (online)──▶ PAYMENT_PENDING ──confirm ok──▶ COMPLETED
 *    │                            │                          └──confirm lỗi──▶ PAYMENT_FAILED
 *    ├──stock.failed──▶ STOCK_FAILED
 *    ├──user huỷ──▶ CANCELLED   (cũng từ STOCK_RESERVED / PAYMENT_PENDING)
 *    └──quá hạn──▶ EXPIRED      (PENDING quá pending-timeout; STOCK_RESERVED/PAYMENT_PENDING quá reservedUntil)
 * </pre>
 *
 * Trạng thái cuối: COMPLETED, STOCK_FAILED, PAYMENT_FAILED, CANCELLED, EXPIRED.
 */
public enum OrderStatus {
    /** Đơn vừa tạo, chờ product giữ hàng */
    PENDING,
    /** Đã giữ hàng, chờ thanh toán trước reservedUntil */
    STOCK_RESERVED,
    /** Không giữ được hàng (hết hàng, giá đổi, sản phẩm không tồn tại) */
    STOCK_FAILED,
    /** Đang chờ cổng thanh toán xác nhận */
    PAYMENT_PENDING,
    /** Thanh toán thành công */
    COMPLETED,
    /** Thanh toán thất bại, hàng đã được hoàn kho */
    PAYMENT_FAILED,
    /** User huỷ, hàng đã được hoàn kho */
    CANCELLED,
    /** Quá hạn giữ hàng / chờ quá lâu, hàng đã được hoàn kho; user đặt lại đơn mới */
    EXPIRED;

    public boolean isFinal() {
        return this == COMPLETED || this == STOCK_FAILED || this == PAYMENT_FAILED
                || this == CANCELLED || this == EXPIRED;
    }

    /** Đơn đang giữ hàng và chờ thanh toán */
    public boolean isHoldingStock() {
        return this == STOCK_RESERVED || this == PAYMENT_PENDING;
    }
}
