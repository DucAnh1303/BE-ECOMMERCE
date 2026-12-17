package web.com.auth.vendorapproval.infrastructure;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import web.com.auth.vendorapproval.application.VendorApprovalProperties;

/**
 * Đẩy {@link VendorApprovalEvent} lên Kafka <b>sau khi transaction commit</b>
 * (tránh gửi thông báo cho tài khoản bị rollback).
 *
 * <p>Thông báo không critical: lỗi Kafka chỉ log, không làm hỏng đăng ký / duyệt.
 * ADMIN vẫn thấy danh sách chờ duyệt qua REST {@code GET /api/v1/user/vendor-approvals}.
 */
@Log4j2
@Component
@RequiredArgsConstructor
public class VendorApprovalEventPublisher {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final VendorApprovalProperties props;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onVendorApprovalEvent(VendorApprovalEvent event) {
        if (event.getRecipientIds() == null || event.getRecipientIds().isEmpty()) {
            log.warn("[VendorApproval] {} vendorId={} – không có ADMIN nào nhận thông báo",
                    event.getEventType(), event.getVendorId());
            return;
        }
        try {
            String payload = objectMapper.writeValueAsString(event);
            kafkaTemplate.send(props.getTopic(), String.valueOf(event.getVendorId()), payload)
                    .whenComplete((res, ex) -> {
                        if (ex != null) {
                            log.error("[VendorApproval] Gửi Kafka thất bại {} vendorId={}: {}",
                                    event.getEventType(), event.getVendorId(), ex.getMessage());
                        } else {
                            log.info("[VendorApproval] → {} {} vendorId={} recipients={}",
                                    props.getTopic(), event.getEventType(), event.getVendorId(),
                                    event.getRecipientIds());
                        }
                    });
        } catch (Exception e) {
            log.error("[VendorApproval] Không thể publish {} vendorId={}: {}",
                    event.getEventType(), event.getVendorId(), e.getMessage(), e);
        }
    }
}
