package web.com.auth.vendorapproval.infrastructure;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

/**
 * Sự kiện phát lên topic {@code auth.vendor.approval} (key = vendorId).
 *
 * <p>NOTICE-SERVICE giữ bản parse riêng (JsonNode) – đổi shape phải cập nhật
 * {@code VendorApprovalNotificationListener} bên notice.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class VendorApprovalEvent {

    public enum Type {
        /** Vendor vừa đăng ký → báo ADMIN vào duyệt. */
        VENDOR_REGISTERED,
        /** ADMIN đã chấp nhận. */
        VENDOR_APPROVED,
        /** ADMIN đã từ chối. */
        VENDOR_REJECTED
    }

    private Type eventType;

    private Long vendorId;
    private String userName;
    private String nickName;
    private String email;
    private String phone;

    /** Trạng thái tài khoản vendor sau sự kiện. */
    private String status;

    /** ADMIN nhận thông báo (userId). */
    private List<Long> recipientIds;

    /** true = vendor có chỉ định người duyệt, false = người nhận mặc định. */
    private boolean assignedApprover;

    private Long reviewedBy;
    private String reviewedByName;
    private String rejectReason;

    private Instant occurredAt;
}
