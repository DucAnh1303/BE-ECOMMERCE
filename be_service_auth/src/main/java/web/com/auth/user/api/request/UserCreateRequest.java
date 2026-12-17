package web.com.auth.user.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import web.com.auth.common.validation.PatternUtil;
import web.com.auth.user.domain.RoleEnum;

/** Đăng ký tài khoản (public) hoặc ADMIN tạo hộ. */
@Getter
@Setter
public class UserCreateRequest {

    @NotBlank(message = "{validation.not_blank}")
    @Pattern(regexp = PatternUtil.USERNAME_REGEX, message = "{validation.username}")
    private String userName;

    @NotBlank(message = "{validation.not_blank}")
    @Pattern(regexp = PatternUtil.PASSWORD_REGEX, message = "{validation.password}")
    private String password;

    @NotBlank(message = "{validation.not_blank}")
    @Size(max = 20, message = "{validation.size_max}")
    private String confirmPassword;

    @NotBlank(message = "{validation.not_blank}")
    @Size(max = 100, message = "{validation.size_max}")
    @Pattern(regexp = PatternUtil.EMAIL_REGEX, message = "{validation.email}")
    private String email;

    @NotBlank(message = "{validation.not_blank}")
    @Pattern(regexp = PatternUtil.PHONE_REGEX, message = "{validation.phone}")
    private String phone;

    @Size(max = 100, message = "{validation.size_max}")
    private String nickName;

    /** Mục đích tài khoản: chỉ USER hoặc SELLER_VENDOR được chấp nhận, giá trị khác coi là USER. */
    private RoleEnum role;

    /**
     * (Chỉ khi role = SELLER_VENDOR) userName của ADMIN nhận thông báo duyệt. Bỏ trống / không phải ADMIN
     * → người nhận mặc định.
     */
    @Size(max = 30, message = "{validation.size_max}")
    private String approverUserName;
}
