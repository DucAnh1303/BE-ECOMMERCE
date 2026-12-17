package web.com.auth.vendorapproval.api.request;

import lombok.Getter;
import lombok.Setter;
import web.com.auth.common.paging.PageQuery;
import web.com.auth.user.domain.UserStatus;

/** Tìm tài khoản vendor theo trạng thái duyệt. status = null → PENDING_APPROVAL + REJECTED. */
@Getter
@Setter
public class VendorApprovalSearch extends PageQuery {
    private UserStatus status;
}
