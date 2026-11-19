package web.com.auth.model.request;

import lombok.Getter;
import lombok.Setter;
import web.com.auth.common.BasePageRequest;


@Getter
@Setter
public class UserSearch extends BasePageRequest {
    private String username;
    private String email;
    private String phone;
}
