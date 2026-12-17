package com.service.order.order.infrastructure.kafka;

import org.springframework.stereotype.Component;

import com.service.order.messaging.event.OrderCancelledEvent;
import com.service.order.messaging.event.OrderCreatedEvent;
import com.service.order.messaging.event.OrderExpiredEvent;
import com.service.order.messaging.event.PaymentFailedEvent;
import com.service.order.messaging.event.PaymentSuccessEvent;
import com.service.order.messaging.SagaTopics;
import com.service.order.messaging.outbox.OutboxService;

import lombok.RequiredArgsConstructor;

/**
 * Phát event saga của order qua transactional outbox (không gửi Kafka trực tiếp).
 * Mọi method phải được gọi bên trong transaction của {@code OrderService};
 * key message = orderId để các event của cùng một đơn vào cùng partition.
 */
@Component
@RequiredArgsConstructor
public class OrderEventProducer {

    private final OutboxService outboxService;

    public void publishOrderCreated(OrderCreatedEvent event) {
        outboxService.enqueue(SagaTopics.ORDER_CREATED, event.getOrderId(), event);
    }

    public void publishPaymentSuccess(PaymentSuccessEvent event) {
        outboxService.enqueue(SagaTopics.PAYMENT_SUCCESS, event.getOrderId(), event);
    }

    public void publishPaymentFailed(PaymentFailedEvent event) {
        outboxService.enqueue(SagaTopics.PAYMENT_FAILED, event.getOrderId(), event);
    }

    public void publishOrderCancelled(OrderCancelledEvent event) {
        outboxService.enqueue(SagaTopics.ORDER_CANCELLED, event.getOrderId(), event);
    }

    public void publishOrderExpired(OrderExpiredEvent event) {
        outboxService.enqueue(SagaTopics.ORDER_EXPIRED, event.getOrderId(), event);
    }
}
