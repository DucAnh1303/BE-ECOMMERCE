package web.com.auth.model.request;

import lombok.Getter;
import lombok.Setter;
import web.com.auth.entity.RoleEnum;

@Getter
@Setter
public class UserRequest {

    private String userName;
    private String password;
    private String confirmPassword;
    private String email;
    private String phone;
    private String avatarUrl;
    private String nickName;
    private RoleEnum role;

    /**
     * (Tuỳ chọn – chỉ dùng khi role = SELLER_VENDOR) userName của ADMIN được chỉ định nhận thông báo duyệt.
     * Bỏ trống / không phải ADMIN → gửi cho người nhận mặc định (app.vendor-approval.default-approver-ids
     * hoặc toàn bộ ADMIN).
     */
    private String approverUserName;

}
