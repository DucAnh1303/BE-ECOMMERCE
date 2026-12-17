package web.com.auth.auth.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RefreshTokenRequest {

    @NotBlank(message = "{validation.not_blank}")
    @Size(max = 4096, message = "{validation.size_max}")
    private String refreshToken;
}
