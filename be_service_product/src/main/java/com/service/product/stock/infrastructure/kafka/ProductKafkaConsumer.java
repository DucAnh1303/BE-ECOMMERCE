package com.service.product.stock.infrastructure.kafka;

import com.service.product.stock.application.StockService;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.service.product.messaging.event.OrderCreatedEvent;
import com.service.product.messaging.event.OrderOutcomeEvent;
import com.service.product.messaging.SagaTopics;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Consumer saga phía product. Chỉ parse rồi gọi {@link StockService}; khử trùng và
 * kiểm tra trạng thái nằm trong service. Lỗi thì ném ra để error handler retry
 * 3 lần × 2s rồi đẩy vào {@link SagaTopics#DLQ}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProductKafkaConsumer {

    private static final String GROUP_PRODUCT = "product-service-group";

    private final StockService stockService;
    private final ObjectMapper objectMapper;

    @KafkaListener(topics = SagaTopics.ORDER_CREATED, groupId = GROUP_PRODUCT,
            containerFactory = "kafkaListenerContainerFactory")
    public void onOrderCreated(ConsumerRecord<String, Object> record, Acknowledgment ack) {
        stockService.reserveStock(parseEvent(record.value(), OrderCreatedEvent.class));
        ack.acknowledge();
    }

    @KafkaListener(topics = SagaTopics.PAYMENT_SUCCESS, groupId = GROUP_PRODUCT,
            containerFactory = "kafkaListenerContainerFactory")
    public void onPaymentSuccess(ConsumerRecord<String, Object> record, Acknowledgment ack) {
        stockService.confirmStock(parseEvent(record.value(), OrderOutcomeEvent.class));
        ack.acknowledge();
    }

    @KafkaListener(topics = {SagaTopics.PAYMENT_FAILED, SagaTopics.ORDER_CANCELLED, SagaTopics.ORDER_EXPIRED},
            groupId = GROUP_PRODUCT, containerFactory = "kafkaListenerContainerFactory")
    public void onOrderReleased(ConsumerRecord<String, Object> record, Acknowledgment ack) {
        stockService.releaseStock(parseEvent(record.value(), OrderOutcomeEvent.class), record.topic());
        ack.acknowledge();
    }

    /**
     * Value được JsonDeserializer đọc thành Map (không type header); hỗ trợ thêm chuỗi JSON.
     */
    private <T> T parseEvent(Object value, Class<T> clazz) {
        if (value == null) {
            throw new IllegalArgumentException("Message rỗng cho " + clazz.getSimpleName());
        }
        try {
            if (value instanceof String str) {
                return objectMapper.readValue(str, clazz);
            }
            if (value instanceof byte[] bytes) {
                return objectMapper.readValue(bytes, clazz);
            }
            return objectMapper.convertValue(value, clazz);
        } catch (Exception e) {
            throw new IllegalArgumentException("Không parse được " + clazz.getSimpleName() + ": " + e.getMessage(), e);
        }
    }
}
