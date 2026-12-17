package web.com.auth.user.domain;

/**
 * Trạng thái phê duyệt tài khoản.
 * <ul>
 *   <li>{@link #ACTIVE}: được đăng nhập bình thường (mặc định cho USER, và cho bản ghi cũ có status = null).</li>
 *   <li>{@link #PENDING_APPROVAL}: tài khoản SELLER_VENDOR vừa đăng ký, chờ ADMIN xác nhận.</li>
 *   <li>{@link #REJECTED}: ADMIN đã từ chối, phải liên hệ ADMIN để được xét duyệt lại.</li>
 * </ul>
 */
public enum UserStatus {
    ACTIVE,
    PENDING_APPROVAL,
    REJECTED
}
