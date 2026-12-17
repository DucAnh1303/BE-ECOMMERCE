package web.com.auth.user.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import web.com.auth.common.validation.PatternUtil;

/**
 * User tự cập nhật hồ sơ ({@code PUT /me}); ảnh đại diện đổi riêng qua {@code PUT /me/avatar}.
 * Đổi mật khẩu: gửi {@code password} + {@code confirmPassword} kèm {@code currentPassword}.
 * Để trống {@code password} = giữ mật khẩu cũ.
 */
@Getter
@Setter
public class UserUpdateRequest {

    @NotBlank(message = "{validation.not_blank}")
    @Size(max = 100, message = "{validation.size_max}")
    @Pattern(regexp = PatternUtil.EMAIL_REGEX, message = "{validation.email}")
    private String email;

    @NotBlank(message = "{validation.not_blank}")
    @Pattern(regexp = PatternUtil.PHONE_REGEX, message = "{validation.phone}")
    private String phone;

    @Size(max = 100, message = "{validation.size_max}")
    private String nickName;

    @Size(max = 100, message = "{validation.size_max}")
    private String currentPassword;

    @Pattern(regexp = PatternUtil.OPTIONAL_PASSWORD_REGEX, message = "{validation.password}")
    private String password;

    @Size(max = 20, message = "{validation.size_max}")
    private String confirmPassword;
}
