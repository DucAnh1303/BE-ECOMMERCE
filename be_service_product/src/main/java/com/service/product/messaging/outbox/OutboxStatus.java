package com.service.product.messaging.outbox;

/**
 * Trạng thái một bản ghi outbox.
 */
public enum OutboxStatus {
    /** Chờ gửi lên Kafka */
    NEW,
    /** Đã gửi thành công */
    SENT,
    /** Gửi lỗi quá số lần cho phép, cần xử lý tay */
    FAILED
}
