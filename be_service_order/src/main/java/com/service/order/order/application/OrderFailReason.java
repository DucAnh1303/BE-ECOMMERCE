package com.service.order.order.application;

/**
 * Mã lý do đơn hàng thất bại/kết thúc, lưu ở {@code OrderEntity.failReason}.
 * FE hiển thị theo mã (kèm {@code failParams}), không hiển thị câu chữ của BE.
 * Các mã do product gửi về (OUT_OF_STOCK, PRODUCT_NOT_FOUND, PRICE_CHANGED,
 * INVALID_ORDER) được lưu nguyên.
 */
public final class OrderFailReason {

    public static final String CANCELLED_BY_USER = "CANCELLED_BY_USER";
    public static final String PAYMENT_DECLINED = "PAYMENT_DECLINED";
    /** Giữ hàng quá reservedUntil mà chưa thanh toán */
    public static final String RESERVATION_EXPIRED = "RESERVATION_EXPIRED";
    /** Đơn PENDING chờ product phản hồi quá pending-timeout */
    public static final String STOCK_TIMEOUT = "STOCK_TIMEOUT";

    private OrderFailReason() {
    }
}
