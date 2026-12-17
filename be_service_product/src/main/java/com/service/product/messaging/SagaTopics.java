package com.service.product.messaging;

/**
 * Tên topic của saga đặt hàng (bản copy phía product).
 * Nguồn chuẩn: {@code be_service_order/.../messaging/SagaTopics}; đổi tên phải sửa đồng bộ
 * order, product và notice.
 */
public final class SagaTopics {

    // ─── Product nhận ─────────────────────────────────────────────────────────
    public static final String ORDER_CREATED = "order.created";
    public static final String PAYMENT_SUCCESS = "order.payment.success";
    public static final String PAYMENT_FAILED = "order.payment.failed";
    public static final String ORDER_CANCELLED = "order.cancelled";
    public static final String ORDER_EXPIRED = "order.expired";

    // ─── Product phát ─────────────────────────────────────────────────────────
    public static final String STOCK_RESERVED = "order.stock.reserved";
    public static final String STOCK_FAILED = "order.stock.failed";
    public static final String STOCK_RELEASED = "order.stock.released";

    public static final String DLQ = "product.dlq";

    private SagaTopics() {
    }
}
