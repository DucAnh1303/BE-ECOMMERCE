package web.com.auth.common.error;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Mã lỗi ổn định của auth-service. {@code name()} là trường {@code error} trả cho FE;
 * {@code messageKey} được dịch theo {@code Accept-Language} (i18n/messages_{vi,en}.properties).
 * Không đổi tên mã đã phát hành.
 */
@Getter
public enum ErrorCode {

    // ─── AUTH ─────────────────────────────────────────────────────────────────
    USER_NOT_FOUND          (HttpStatus.NOT_FOUND,            "error.auth.user_not_found"),
    INVALID_PASSWORD        (HttpStatus.UNAUTHORIZED,         "error.auth.invalid_password"),
    INVALID_TOKEN           (HttpStatus.UNAUTHORIZED,         "error.auth.invalid_token"),
    INVALID_REFRESH_TOKEN   (HttpStatus.UNAUTHORIZED,         "error.auth.invalid_refresh_token"),
    TOKEN_BLACKLISTED       (HttpStatus.UNAUTHORIZED,         "error.auth.token_blacklisted"),
    /** Access token hết hạn → FE gọi /refresh rồi gửi lại request */
    TOKEN_EXPIRED           (HttpStatus.UNAUTHORIZED,         "error.auth.token_expired"),
    /** Token đã bị thu hồi (logout / đăng nhập nơi khác) → FE đăng xuất */
    TOKEN_REVOKED           (HttpStatus.UNAUTHORIZED,         "error.auth.token_revoked"),
    /** Refresh token hết hạn → FE đăng xuất */
    REFRESH_TOKEN_EXPIRED   (HttpStatus.UNAUTHORIZED,         "error.auth.refresh_token_expired"),
    /** Refresh token đã xoay vòng bị dùng lại → toàn bộ phiên bị thu hồi */
    REFRESH_TOKEN_REUSED    (HttpStatus.UNAUTHORIZED,         "error.auth.refresh_token_reused"),
    UNAUTHORIZED            (HttpStatus.UNAUTHORIZED,         "error.auth.unauthorized"),
    ACCESS_DENIED           (HttpStatus.FORBIDDEN,            "error.auth.access_denied"),
    ACCOUNT_PENDING_APPROVAL(HttpStatus.FORBIDDEN,            "error.auth.account_pending_approval"),
    ACCOUNT_REJECTED        (HttpStatus.FORBIDDEN,            "error.auth.account_rejected"),

    // ─── VENDOR APPROVAL ───────────────────────────────────────────────────────
    NOT_VENDOR_ACCOUNT      (HttpStatus.BAD_REQUEST,          "error.vendor.not_vendor_account"),
    INVALID_APPROVAL_STATE  (HttpStatus.CONFLICT,             "error.vendor.invalid_approval_state"),
    REJECT_REASON_TOO_LONG  (HttpStatus.BAD_REQUEST,          "error.vendor.reject_reason_too_long"),

    // ─── USER ──────────────────────────────────────────────────────────────────
    // Định dạng/bắt buộc do Bean Validation kiểm tra (INVALID_REQUEST + fields); các mã dưới cần tra DB
    USERNAME_ALREADY_EXISTS (HttpStatus.CONFLICT,             "error.user.username_already_exists"),
    EMAIL_ALREADY_EXISTS    (HttpStatus.CONFLICT,             "error.user.email_already_exists"),
    PHONE_ALREADY_EXISTS    (HttpStatus.CONFLICT,             "error.user.phone_already_exists"),
    PASSWORD_CONFIRM_MISMATCH(HttpStatus.BAD_REQUEST,         "error.user.password_confirm_mismatch"),
    CURRENT_PASSWORD_INVALID(HttpStatus.BAD_REQUEST,          "error.user.current_password_invalid"),
    CANNOT_UPDATE_ADMIN     (HttpStatus.FORBIDDEN,            "error.user.cannot_update_admin"),
    /** Xoá ADMIN gốc hoặc tự xoá chính mình */
    CANNOT_DELETE_USER      (HttpStatus.FORBIDDEN,            "error.user.cannot_delete"),
    AVATAR_NOT_FOUND        (HttpStatus.NOT_FOUND,            "error.user.avatar_not_found"),
    AVATAR_REQUIRED         (HttpStatus.BAD_REQUEST,          "error.user.avatar_required"),
    AVATAR_INVALID_TYPE     (HttpStatus.BAD_REQUEST,          "error.user.avatar_invalid_type"),
    AVATAR_TOO_LARGE        (HttpStatus.BAD_REQUEST,          "error.user.avatar_too_large"),

    // ─── COMMON ────────────────────────────────────────────────────────────────
    INVALID_REQUEST         (HttpStatus.BAD_REQUEST,          "error.validation.invalid_request"),
    MALFORMED_REQUEST       (HttpStatus.BAD_REQUEST,          "error.general.malformed_request"),
    /** args: {0} = giá trị sort không hợp lệ */
    INVALID_SORT            (HttpStatus.BAD_REQUEST,          "error.general.invalid_sort"),
    NOT_FOUND               (HttpStatus.NOT_FOUND,            "error.general.not_found"),
    METHOD_NOT_ALLOWED      (HttpStatus.METHOD_NOT_ALLOWED,   "error.general.method_not_allowed"),
    DATA_CONFLICT           (HttpStatus.CONFLICT,             "error.general.data_conflict"),
    SERVICE_UNAVAILABLE     (HttpStatus.SERVICE_UNAVAILABLE,  "error.general.service_unavailable"),
    INTERNAL_SERVER_ERROR   (HttpStatus.INTERNAL_SERVER_ERROR,"error.general.internal_server");

    // ──────────────────────────────────────────────────────────────────────────

    private final HttpStatus httpStatus;
    private final String messageKey;

    ErrorCode(HttpStatus httpStatus, String messageKey) {
        this.httpStatus = httpStatus;
        this.messageKey = messageKey;
    }
}
