package com.service.order.order.infrastructure.kafka;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.service.order.config.KafkaConfig;
import com.service.order.messaging.event.StockFailedEvent;
import com.service.order.messaging.event.StockReleasedEvent;
import com.service.order.messaging.event.StockReservedEvent;
import com.service.order.messaging.SagaTopics;
import com.service.order.order.application.OrderService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Nhận kết quả giữ hàng từ product. Consumer chỉ parse rồi gọi {@link OrderService};
 * khử trùng và kiểm tra trạng thái nằm trong service. Lỗi thì ném ra để error handler
 * retry 3 lần × 2s rồi đẩy vào {@link SagaTopics#DLQ}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderEventConsumer {

    private final OrderService orderService;
    private final ObjectMapper objectMapper;

    @KafkaListener(topics = SagaTopics.STOCK_RESERVED, groupId = KafkaConfig.GROUP_ORDER_SERVICE,
            containerFactory = "kafkaListenerContainerFactory")
    public void onStockReserved(ConsumerRecord<String, Object> record, Acknowledgment ack) {
        orderService.handleStockReserved(parseEvent(record.value(), StockReservedEvent.class));
        ack.acknowledge();
    }

    @KafkaListener(topics = SagaTopics.STOCK_FAILED, groupId = KafkaConfig.GROUP_ORDER_SERVICE,
            containerFactory = "kafkaListenerContainerFactory")
    public void onStockFailed(ConsumerRecord<String, Object> record, Acknowledgment ack) {
        orderService.handleStockFailed(parseEvent(record.value(), StockFailedEvent.class));
        ack.acknowledge();
    }

    @KafkaListener(topics = SagaTopics.STOCK_RELEASED, groupId = KafkaConfig.GROUP_ORDER_SERVICE,
            containerFactory = "kafkaListenerContainerFactory")
    public void onStockReleased(ConsumerRecord<String, Object> record, Acknowledgment ack) {
        orderService.handleStockReleased(parseEvent(record.value(), StockReleasedEvent.class));
        ack.acknowledge();
    }

    /**
     * Value được JsonDeserializer đọc thành Map (không type header); một số producer cũ
     * gửi chuỗi JSON lồng — xử lý cả hai trường hợp.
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
