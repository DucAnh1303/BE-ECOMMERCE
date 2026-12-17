package web.com.auth.user.api.request;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import web.com.auth.common.paging.PageQuery;

/** ADMIN tìm user (khớp một phần, không phân biệt hoa thường). sort: createTime | userName. */
@Getter
@Setter
public class UserSearch extends PageQuery {

    @Size(max = 100, message = "{validation.size_max}")
    private String username;

    @Size(max = 100, message = "{validation.size_max}")
    private String email;

    @Size(max = 20, message = "{validation.size_max}")
    private String phone;
}
