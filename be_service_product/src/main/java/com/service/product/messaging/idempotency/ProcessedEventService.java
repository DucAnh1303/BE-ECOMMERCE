package com.service.product.messaging.idempotency;

import java.time.Duration;
import java.time.Instant;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Khử trùng event phía consumer (idempotent consumer).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessedEventService {

    private final ProcessedEventRepository repository;

    @Value("${app.idempotency.retention:30d}")
    private Duration retention;

    /**
     * Đánh dấu event đã xử lý. Phải gọi trong transaction của handler nghiệp vụ:
     * nếu handler lỗi thì dấu này rollback theo và event sẽ được xử lý lại.
     *
     * @return {@code true} nếu event mới, {@code false} nếu đã xử lý trước đó (bỏ qua)
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean markIfNew(String eventId, String topic) {
        if (eventId == null || eventId.isBlank()) {
            // Event cũ chưa có eventId: dựa vào kiểm tra trạng thái của handler
            return true;
        }
        if (repository.existsById(eventId)) {
            log.info("[Idempotency] Bỏ qua event trùng eventId={} topic={}", eventId, topic);
            return false;
        }
        repository.save(new ProcessedEventEntity(eventId, topic, Instant.now()));
        return true;
    }

    @Scheduled(cron = "${app.idempotency.cleanup-cron:0 30 3 * * *}")
    @Transactional
    public void cleanup() {
        int deleted = repository.deleteProcessedBefore(Instant.now().minus(retention));
        if (deleted > 0) {
            log.info("[Idempotency] Đã dọn {} bản ghi processed event", deleted);
        }
    }
}
