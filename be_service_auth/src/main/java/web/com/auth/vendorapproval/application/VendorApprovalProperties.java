package web.com.auth.vendorapproval.application;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * Cấu hình luồng duyệt tài khoản SELLER_VENDOR – bind từ prefix {@code app.vendor-approval}.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "app.vendor-approval")
public class VendorApprovalProperties {

    /** Bật/tắt yêu cầu duyệt. false = vendor đăng ký xong được ACTIVE ngay (hành vi cũ). */
    private boolean enabled = true;

    /**
     * userId các ADMIN nhận thông báo mặc định khi vendor không chỉ định người duyệt.
     * Rỗng = gửi cho toàn bộ tài khoản có role ADMIN.
     */
    private List<Long> defaultApproverIds = new ArrayList<>();

    /** Kafka topic phát sự kiện duyệt vendor (NOTICE-SERVICE consume). */
    private String topic = "auth.vendor.approval";

    /** Thông tin liên hệ ADMIN trả về cho vendor khi bị từ chối / đang chờ duyệt. */
    private String supportContact = "";
}
