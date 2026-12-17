package com.service.notice.notice.notification.infrastructure.kafka;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.service.notice.notice.notification.domain.NotificationMessage;
import com.service.notice.notice.notification.domain.NotificationMessage.Severity;
import com.service.notice.notice.notification.application.NotificationDispatcher;
import com.service.notice.notice.notification.domain.BusinessType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Consume sự kiện duyệt tài khoản vendor của AUTH-SERVICE → đẩy STOMP tới từng ADMIN trong {@code recipientIds}.
 *
 * <pre>
 * {
 *   "eventType": "VENDOR_REGISTERED" | "VENDOR_APPROVED" | "VENDOR_REJECTED",
 *   "vendorId": 12, "userName": "...", "nickName": "...", "email": "...", "phone": "...",
 *   "status": "PENDING_APPROVAL" | "ACTIVE" | "REJECTED",
 *   "recipientIds": [1, 5], "assignedApprover": false,
 *   "reviewedBy": 1, "reviewedByName": "admin", "rejectReason": "...",
 *   "occurredAt": "2026-11-30T10:00:00Z"
 * }
 * </pre>
 * Shape phải khớp {@code web.com.auth.event.VendorApprovalEvent} bên auth.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class VendorApprovalNotificationListener {

    public static final String TOPIC_VENDOR_APPROVAL = "auth.vendor.approval";

    private final NotificationDispatcher dispatcher;
    private final ObjectMapper objectMapper;

    @KafkaListener(topics = TOPIC_VENDOR_APPROVAL)
    public void onVendorApproval(ConsumerRecord<String, String> record) {
        try {
            JsonNode event = parse(record.value());
            if (event == null || !event.path("recipientIds").isArray() || event.path("recipientIds").isEmpty()) {
                log.warn("[Kafka] {} bỏ qua message thiếu recipientIds: {}", record.topic(), record.value());
                return;
            }
            String type = event.path("eventType").asText("VENDOR_REGISTERED");
            String vendor = displayName(event);

            Severity severity;
            String title;
            String content;
            switch (type) {
                case "VENDOR_APPROVED" -> {
                    severity = Severity.SUCCESS;
                    title = "Đã duyệt tài khoản người bán";
                    content = "Tài khoản " + vendor + " đã được " + reviewer(event) + " chấp nhận.";
                }
                case "VENDOR_REJECTED" -> {
                    severity = Severity.WARNING;
                    title = "Đã từ chối tài khoản người bán";
                    String reason = event.path("rejectReason").asText("");
                    content = "Tài khoản " + vendor + " đã bị " + reviewer(event) + " từ chối"
                            + (reason.isBlank() ? "." : ": " + reason);
                }
                default -> {
                    severity = Severity.WARNING;
                    title = "Tài khoản người bán chờ duyệt";
                    content = "Tài khoản " + vendor + " vừa đăng ký bán hàng và đang chờ bạn xác nhận.";
                }
            }

            @SuppressWarnings("unchecked")
            Map<String, Object> data = objectMapper.convertValue(event, LinkedHashMap.class);
            data.remove("recipientIds");

            for (JsonNode recipient : event.get("recipientIds")) {
                // Mỗi người nhận 1 bản riêng (sendToUser set userId lên message)
                NotificationMessage message = NotificationMessage.builder()
                        .business(BusinessType.VENDOR_APPROVAL).type(type).severity(severity)
                        .title(title).content(content).data(data)
                        .build();
                dispatcher.sendToUser(recipient.asLong(), message);
            }
        } catch (Exception e) {
            // Thông báo realtime không critical → log và bỏ qua
            log.error("[Kafka] Lỗi xử lý {} offset={}: {}", record.topic(), record.offset(), e.getMessage(), e);
        }
    }

    private static String displayName(JsonNode e) {
        String userName = e.path("userName").asText("");
        String nick = e.path("nickName").asText("");
        return nick.isBlank() || nick.equals(userName) ? "\"" + userName + "\"" : "\"" + nick + "\" (" + userName + ")";
    }

    private static String reviewer(JsonNode e) {
        String name = e.path("reviewedByName").asText("");
        return name.isBlank() ? "quản trị viên" : "admin " + name;
    }

    private JsonNode parse(String value) throws Exception {
        if (value == null) {
            return null;
        }
        JsonNode node = objectMapper.readTree(value);
        return node.isTextual() ? objectMapper.readTree(node.asText()) : node;
    }
}
