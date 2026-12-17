package com.service.product.messaging.outbox;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Ghi event vào outbox. Bắt buộc gọi bên trong transaction nghiệp vụ
 * ({@link Propagation#MANDATORY}) để event và dữ liệu commit/rollback cùng nhau.
 *
 * <p>Mỗi event được gắn {@code eventId} (UUID) và {@code occurredAt} (ISO-8601 UTC)
 * vào JSON, để consumer khử trùng theo {@code eventId}.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OutboxService {

    private final OutboxEventRepository outboxRepository;
    private final ObjectMapper objectMapper;

    @Transactional(propagation = Propagation.MANDATORY)
    public String enqueue(String topic, Object aggregateId, Object event) {
        String eventId = UUID.randomUUID().toString();
        Instant now = Instant.now();

        ObjectNode payload = objectMapper.valueToTree(event);
        payload.put("eventId", eventId);
        payload.put("occurredAt", now.toString());

        String key = String.valueOf(aggregateId);
        outboxRepository.save(OutboxEventEntity.builder()
                .eventId(eventId)
                .aggregateId(key)
                .topic(topic)
                .msgKey(key)
                .payload(payload.toString())
                .status(OutboxStatus.NEW)
                .attempts(0)
                .createTime(now)
                .build());
        log.debug("[Outbox] Đã ghi event topic={} key={} eventId={}", topic, key, eventId);
        return eventId;
    }
}
