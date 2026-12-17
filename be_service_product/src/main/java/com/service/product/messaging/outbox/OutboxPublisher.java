package com.service.product.messaging.outbox;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import lombok.extern.slf4j.Slf4j;

/**
 * Định kỳ đọc outbox và gửi lên Kafka.
 *
 * <ul>
 *   <li>Khoá lô bằng SKIP LOCKED nên chạy nhiều instance vẫn không gửi trùng.</li>
 *   <li>Gửi đồng bộ, chờ broker xác nhận rồi mới đánh dấu SENT (at-least-once,
 *       consumer khử trùng theo eventId).</li>
 *   <li>Gặp lỗi thì dừng lô hiện tại để giữ đúng thứ tự event theo thời gian ghi.</li>
 * </ul>
 */
@Slf4j
@Component
public class OutboxPublisher {

    private final OutboxEventRepository outboxRepository;
    private final KafkaTemplate<String, String> outboxKafkaTemplate;
    private final TransactionTemplate transactionTemplate;
    private final OutboxProperties props;

    public OutboxPublisher(OutboxEventRepository outboxRepository,
                           @Qualifier("outboxKafkaTemplate") KafkaTemplate<String, String> outboxKafkaTemplate,
                           TransactionTemplate transactionTemplate,
                           OutboxProperties props) {
        this.outboxRepository = outboxRepository;
        this.outboxKafkaTemplate = outboxKafkaTemplate;
        this.transactionTemplate = transactionTemplate;
        this.props = props;
    }

    @Scheduled(fixedDelayString = "${app.outbox.poll-interval:500ms}")
    public void publishPending() {
        transactionTemplate.executeWithoutResult(status -> {
            List<OutboxEventEntity> batch = outboxRepository.lockBatch(
                    OutboxStatus.NEW, PageRequest.of(0, props.getBatchSize()));
            for (OutboxEventEntity event : batch) {
                if (!send(event)) {
                    break;
                }
            }
        });
    }

    private boolean send(OutboxEventEntity event) {
        try {
            outboxKafkaTemplate.send(event.getTopic(), event.getMsgKey(), event.getPayload())
                    .get(props.getSendTimeout().toMillis(), TimeUnit.MILLISECONDS);
            event.setStatus(OutboxStatus.SENT);
            event.setSentAt(Instant.now());
            event.setLastError(null);
            log.info("[Outbox] Đã gửi topic={} key={} eventId={}", event.getTopic(), event.getMsgKey(), event.getEventId());
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            markFailedAttempt(event, e);
            return false;
        } catch (Exception e) {
            markFailedAttempt(event, e);
            return false;
        }
    }

    private void markFailedAttempt(OutboxEventEntity event, Exception e) {
        event.setAttempts(event.getAttempts() + 1);
        String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        event.setLastError(message.length() > 500 ? message.substring(0, 500) : message);
        if (event.getAttempts() >= props.getMaxAttempts()) {
            event.setStatus(OutboxStatus.FAILED);
            log.error("[Outbox] Gửi thất bại quá {} lần, chuyển FAILED topic={} key={} eventId={}",
                    props.getMaxAttempts(), event.getTopic(), event.getMsgKey(), event.getEventId(), e);
        } else {
            log.warn("[Outbox] Gửi lỗi lần {} topic={} key={}: {}",
                    event.getAttempts(), event.getTopic(), event.getMsgKey(), message);
        }
    }

    /** Dọn bản ghi đã gửi quá thời gian lưu giữ, chạy mỗi giờ. */
    @Scheduled(cron = "${app.outbox.cleanup-cron:0 0 * * * *}")
    public void cleanupSent() {
        Instant before = Instant.now().minus(props.getRetention());
        Integer deleted = transactionTemplate.execute(s -> outboxRepository.deleteSentBefore(OutboxStatus.SENT, before));
        if (deleted != null && deleted > 0) {
            log.info("[Outbox] Đã dọn {} event SENT trước {}", deleted, before);
        }
    }
}
