package com.service.product.messaging.outbox;

import java.time.Instant;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Transactional outbox: event được ghi vào bảng này trong CÙNG transaction với
 * thay đổi nghiệp vụ, sau đó {@link OutboxPublisher} mới gửi lên Kafka.
 * Nhờ vậy không có chuyện "DB đã commit mà event mất" hoặc "event đã gửi mà DB rollback".
 */
@Entity
@Table(name = "tb_outbox_event", indexes = {
        @Index(name = "idx_outbox_status_id", columnList = "status, id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OutboxEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 36)
    private String eventId;

    @Column(name = "aggregate_id", nullable = false, length = 64)
    private String aggregateId;

    @Column(name = "topic", nullable = false, length = 100)
    private String topic;

    @Column(name = "msg_key", nullable = false, length = 100)
    private String msgKey;

    @Column(name = "payload", nullable = false, columnDefinition = "TEXT")
    private String payload;

    // VARCHAR thay vì ENUM của MySQL: thêm giá trị enum mới không cần ALTER bảng
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", nullable = false, length = 20)
    private OutboxStatus status;

    @Column(name = "attempts", nullable = false)
    private int attempts;

    @Column(name = "last_error", length = 500)
    private String lastError;

    @Column(name = "create_time", nullable = false)
    private Instant createTime;

    @Column(name = "sent_at")
    private Instant sentAt;
}
