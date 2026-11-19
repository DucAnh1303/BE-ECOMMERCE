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

}
