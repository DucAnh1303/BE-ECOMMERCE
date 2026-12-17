package com.service.notice.notice.notification.infrastructure.kafka;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.service.notice.notice.notification.domain.NotificationMessage;
import com.service.notice.notice.notification.domain.NotificationMessage.Severity;
import com.service.notice.notice.notification.application.NotificationDispatcher;
import com.service.notice.notice.messaging.SagaTopics;
import com.service.notice.notice.notification.domain.BusinessType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Consume Saga events của ORDER/PRODUCT service → chuyển thành thông báo realtime.
 *
 * <p>Consumer group riêng ({@code notice-service-group}) nên KHÔNG tranh message với order-service.
 * Value đọc dạng JSON string → parse {@link JsonNode}, không phụ thuộc class event của service khác.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderEventNotificationListener {

    private final NotificationDispatcher dispatcher;
    private final ObjectMapper objectMapper;

    @KafkaListener(topics = SagaTopics.ORDER_CREATED)
    public void onOrderCreated(ConsumerRecord<String, String> record) {
        handle(record, BusinessType.ORDER, "ORDER_CREATED", Severity.INFO,
                "Đặt hàng thành công", e -> "Đơn hàng #" + orderId(e) + " đã được tạo, đang giữ hàng.");
    }

    @KafkaListener(topics = SagaTopics.STOCK_RESERVED)
    public void onStockReserved(ConsumerRecord<String, String> record) {
        handle(record, BusinessType.ORDER, "STOCK_RESERVED", Severity.SUCCESS,
                "Đã giữ hàng", e -> "Đơn hàng #" + orderId(e) + " đã được giữ hàng, vui lòng thanh toán trước khi hết hạn.");
    }

    @KafkaListener(topics = SagaTopics.STOCK_FAILED)
    public void onStockFailed(ConsumerRecord<String, String> record) {
        handle(record, BusinessType.ORDER, "STOCK_FAILED", Severity.ERROR,
                "Không giữ được hàng", e -> "Đơn hàng #" + orderId(e) + " thất bại: " + stockFailedText(e));
    }

    @KafkaListener(topics = SagaTopics.STOCK_RELEASED)
    public void onStockReleased(ConsumerRecord<String, String> record) {
        handle(record, BusinessType.ORDER, "ORDER_EXPIRED", Severity.WARNING,
                "Đơn hàng hết hạn", e -> "Đơn hàng #" + orderId(e) + " đã hết thời gian giữ hàng, vui lòng đặt lại.");
    }

    @KafkaListener(topics = SagaTopics.ORDER_EXPIRED)
    public void onOrderExpired(ConsumerRecord<String, String> record) {
        handle(record, BusinessType.ORDER, "ORDER_EXPIRED", Severity.WARNING,
                "Đơn hàng hết hạn", e -> "Đơn hàng #" + orderId(e) + " đã hết thời gian giữ hàng, vui lòng đặt lại.");
    }

    @KafkaListener(topics = SagaTopics.ORDER_CANCELLED)
    public void onOrderCancelled(ConsumerRecord<String, String> record) {
        handle(record, BusinessType.ORDER, "ORDER_CANCELLED", Severity.INFO,
                "Đã huỷ đơn", e -> "Đơn hàng #" + orderId(e) + " đã được huỷ.");
    }

    @KafkaListener(topics = SagaTopics.PAYMENT_SUCCESS)
    public void onPaymentSuccess(ConsumerRecord<String, String> record) {
        handle(record, BusinessType.PAYMENT, "PAYMENT_SUCCESS", Severity.SUCCESS,
                "Thanh toán thành công", e -> "Đơn hàng #" + orderId(e) + " đã thanh toán "
                        + e.path("paidAmount").asText(e.path("totalAmount").asText("")) + "đ.");
    }

    @KafkaListener(topics = SagaTopics.PAYMENT_FAILED)
    public void onPaymentFailed(ConsumerRecord<String, String> record) {
        handle(record, BusinessType.PAYMENT, "PAYMENT_FAILED", Severity.ERROR,
                "Thanh toán thất bại", e -> "Đơn hàng #" + orderId(e) + " thanh toán thất bại, hàng đã được hoàn lại kho.");
    }

    private static String orderId(JsonNode e) {
        return e.path("orderId").asText();
    }

    /** Diễn giải reasonCode của order.stock.failed thành câu ngắn cho thông báo. */
    private static String stockFailedText(JsonNode e) {
        JsonNode p = e.path("reasonParams");
        return switch (e.path("reasonCode").asText("")) {
            case "OUT_OF_STOCK" -> "sản phẩm #" + p.path("productId").asText() + " chỉ còn "
                    + p.path("available").asText() + " cái.";
            case "PRODUCT_NOT_FOUND" -> "sản phẩm #" + p.path("productId").asText() + " không còn tồn tại.";
            case "PRICE_CHANGED" -> "giá sản phẩm #" + p.path("productId").asText() + " đã thay đổi, vui lòng kiểm tra lại giỏ hàng.";
            default -> "dữ liệu đơn hàng không hợp lệ.";
        };
    }

    // ─────────────────────────────────────────────────────────────────────────────

    private void handle(ConsumerRecord<String, String> record, BusinessType business, String type,
                        Severity severity, String title, java.util.function.Function<JsonNode, String> contentFn) {
        try {
            JsonNode event = parse(record.value());
            if (event == null || !event.hasNonNull("userId")) {
                log.warn("[Kafka] {} bỏ qua message thiếu userId: {}", record.topic(), record.value());
                return;
            }
            Long userId = event.get("userId").asLong();
            @SuppressWarnings("unchecked")
            Map<String, Object> data = objectMapper.convertValue(event, LinkedHashMap.class);

            NotificationMessage message = NotificationMessage.builder()
                    .business(business).type(type).severity(severity)
                    .title(title).content(contentFn.apply(event)).data(data)
                    .build();

            // 1. Gửi riêng cho chủ đơn hàng
            dispatcher.sendToUser(userId, message);

            // 2. Đẩy lên dashboard admin
            dispatcher.broadcast(NotificationMessage.builder()
                    .id(message.getId())
                    .business(BusinessType.ADMIN_ORDER).type(type).severity(severity)
                    .title(title).content(message.getContent()).data(data).userId(userId)
                    .build());
        } catch (Exception e) {
            // Thông báo realtime không critical → log và bỏ qua, không block partition
            log.error("[Kafka] Lỗi xử lý {} offset={}: {}", record.topic(), record.offset(), e.getMessage(), e);
        }
    }

    private JsonNode parse(String value) throws Exception {
        if (value == null) {
            return null;
        }
        JsonNode node = objectMapper.readTree(value);
        // JsonSerializer có thể bị double-encode thành string JSON
        return node.isTextual() ? objectMapper.readTree(node.asText()) : node;
    }
}
