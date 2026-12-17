package web.com.auth.user.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import web.com.auth.common.validation.PatternUtil;

/** ADMIN đặt lại mật khẩu cho tài khoản khác (không cần mật khẩu hiện tại). */
@Getter
@Setter
public class UserPasswordResetRequest {

    @NotBlank(message = "{validation.not_blank}")
    @Pattern(regexp = PatternUtil.PASSWORD_REGEX, message = "{validation.password}")
    private String password;

    @NotBlank(message = "{validation.not_blank}")
    @Size(max = 20, message = "{validation.size_max}")
    private String confirmPassword;
}
