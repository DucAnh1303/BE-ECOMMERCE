package web.com.auth.model.request;

import lombok.Getter;
import lombok.Setter;
import web.com.auth.common.BasePageRequest;
import web.com.auth.entity.UserStatus;

/** Tìm tài khoản vendor theo trạng thái duyệt. status = null → PENDING_APPROVAL + REJECTED. */
@Getter
@Setter
public class VendorApprovalSearch extends BasePageRequest {
    private UserStatus status;
}
