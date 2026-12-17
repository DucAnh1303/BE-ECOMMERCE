package com.service.order.messaging;

/**
 * Tên topic của saga đặt hàng. Đây là nguồn chuẩn: product và notice có bản copy
 * riêng (cùng tên class {@code SagaTopics}), khi đổi phải sửa đồng bộ cả ba nơi.
 *
 * <pre>
 * order.created         order   → product, notice   giữ hàng cho đơn mới
 * order.stock.reserved  product → order, notice     giữ hàng thành công
 * order.stock.failed    product → order, notice     giữ hàng thất bại (reasonCode)
 * order.stock.released  product → order, notice     product tự thu hồi hàng do hết hạn giữ
 * order.payment.success order   → product, notice   thanh toán xong, product chốt reservation
 * order.payment.failed  order   → product, notice   thanh toán lỗi, product hoàn kho
 * order.cancelled       order   → product, notice   user huỷ đơn, product hoàn kho
 * order.expired         order   → product, notice   đơn hết hạn giữ hàng/chờ quá lâu, product hoàn kho
 * order.dlq             dead letter của consumer order
 * </pre>
 */
public final class SagaTopics {

    public static final String ORDER_CREATED = "order.created";
    public static final String STOCK_RESERVED = "order.stock.reserved";
    public static final String STOCK_FAILED = "order.stock.failed";
    public static final String STOCK_RELEASED = "order.stock.released";
    public static final String PAYMENT_SUCCESS = "order.payment.success";
    public static final String PAYMENT_FAILED = "order.payment.failed";
    public static final String ORDER_CANCELLED = "order.cancelled";
    public static final String ORDER_EXPIRED = "order.expired";
    public static final String DLQ = "order.dlq";

    private SagaTopics() {
    }
}
