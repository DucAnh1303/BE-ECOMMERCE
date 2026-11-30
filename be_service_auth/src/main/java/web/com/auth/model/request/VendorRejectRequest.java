package web.com.auth.model.request;

import lombok.Getter;
import lombok.Setter;

/** Body khi ADMIN từ chối tài khoản vendor. */
@Getter
@Setter
public class VendorRejectRequest {
    /** Lý do từ chối (tuỳ chọn, tối đa 500 ký tự) – hiển thị cho vendor khi đăng nhập. */
    private String reason;
}
