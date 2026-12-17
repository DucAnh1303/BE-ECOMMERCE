package com.service.product.messaging.idempotency;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Event Kafka đã xử lý (theo {@code eventId}). Ghi cùng transaction với xử lý
 * nghiệp vụ để một event đến nhiều lần chỉ có tác dụng một lần.
 */
@Entity
@Table(name = "tb_processed_event", indexes = {
        @Index(name = "idx_processed_event_time", columnList = "processed_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProcessedEventEntity {

    @Id
    @Column(name = "event_id", length = 36)
    private String eventId;

    @Column(name = "topic", nullable = false, length = 100)
    private String topic;

    @Column(name = "processed_at", nullable = false)
    private Instant processedAt;
}
