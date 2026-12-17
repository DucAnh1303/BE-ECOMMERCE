package web.com.auth.vendorapproval.api.request;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** Body khi ADMIN từ chối tài khoản vendor. */
@Getter
@Setter
public class VendorRejectRequest {

    /** Lý do từ chối (tuỳ chọn) – hiển thị cho vendor khi đăng nhập. */
    @Size(max = 500, message = "{validation.size_max}")
    private String reason;
}
