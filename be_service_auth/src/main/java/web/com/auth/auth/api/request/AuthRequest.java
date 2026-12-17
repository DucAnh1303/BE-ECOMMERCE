package web.com.auth.auth.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AuthRequest {

    @NotBlank(message = "{validation.not_blank}")
    @Size(max = 30, message = "{validation.size_max}")
    private String userName;
    @NotBlank(message = "{validation.not_blank}")
    @Size(max = 100, message = "{validation.size_max}")
    private String password;
}
