package web.com.auth.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Enum định nghĩa toàn bộ error code của ứng dụng.
 * Mỗi code map đến một message key trong file i18n messages_*.properties.
 */
@Getter
public enum ApiErrorCode {

    // ─── AUTH ─────────────────────────────────────────────────────────────────
    USER_NOT_FOUND          (HttpStatus.NOT_FOUND,            "error.auth.user_not_found"),
    INVALID_PASSWORD        (HttpStatus.UNAUTHORIZED,         "error.auth.invalid_password"),
    INVALID_TOKEN           (HttpStatus.UNAUTHORIZED,         "error.auth.invalid_token"),
    INVALID_REFRESH_TOKEN   (HttpStatus.UNAUTHORIZED,         "error.auth.invalid_refresh_token"),
    TOKEN_BLACKLISTED       (HttpStatus.UNAUTHORIZED,         "error.auth.token_blacklisted"),
    UNAUTHORIZED            (HttpStatus.UNAUTHORIZED,         "error.auth.unauthorized"),
    ACCESS_DENIED           (HttpStatus.FORBIDDEN,            "error.auth.access_denied"),
    ACCOUNT_PENDING_APPROVAL(HttpStatus.FORBIDDEN,            "error.auth.account_pending_approval"),
    ACCOUNT_REJECTED        (HttpStatus.FORBIDDEN,            "error.auth.account_rejected"),

    // ─── VENDOR APPROVAL ───────────────────────────────────────────────────────
    NOT_VENDOR_ACCOUNT      (HttpStatus.BAD_REQUEST,          "error.vendor.not_vendor_account"),
    INVALID_APPROVAL_STATE  (HttpStatus.CONFLICT,             "error.vendor.invalid_approval_state"),
    REJECT_REASON_TOO_LONG  (HttpStatus.BAD_REQUEST,          "error.vendor.reject_reason_too_long"),

    // ─── USER VALIDATION (validUserName, Email, Phone, Password) ──────────────
    USERNAME_REQUIRED       (HttpStatus.BAD_REQUEST,          "error.user.username_required"),
    INVALID_USERNAME_FORMAT (HttpStatus.BAD_REQUEST,          "error.user.invalid_username_format"),
    USERNAME_ALREADY_EXISTS (HttpStatus.CONFLICT,             "error.user.username_already_exists"),

    EMAIL_REQUIRED          (HttpStatus.BAD_REQUEST,          "error.user.email_required"),
    INVALID_EMAIL_FORMAT    (HttpStatus.BAD_REQUEST,          "error.user.invalid_email_format"),
    EMAIL_ALREADY_EXISTS    (HttpStatus.CONFLICT,             "error.user.email_already_exists"),

    PHONE_REQUIRED          (HttpStatus.BAD_REQUEST,          "error.user.phone_required"),
    INVALID_PHONE_FORMAT    (HttpStatus.BAD_REQUEST,          "error.user.invalid_phone_format"),
    PHONE_ALREADY_EXISTS    (HttpStatus.CONFLICT,             "error.user.phone_already_exists"),

    PASSWORD_REQUIRED       (HttpStatus.BAD_REQUEST,          "error.user.password_required"),
    INVALID_PASSWORD_FORMAT (HttpStatus.BAD_REQUEST,          "error.user.invalid_password_format"),
    PASSWORD_CONFIRM_MISMATCH(HttpStatus.BAD_REQUEST,         "error.user.password_confirm_mismatch"),
    CANNOT_UPDATE_ADMIN     (HttpStatus.FORBIDDEN,            "error.user.cannot_update_admin"),

    // ─── VALIDATION ────────────────────────────────────────────────────────────
    INVALID_REQUEST         (HttpStatus.BAD_REQUEST,          "error.validation.invalid_request"),

    // ─── GENERAL ───────────────────────────────────────────────────────────────
    INTERNAL_SERVER_ERROR   (HttpStatus.INTERNAL_SERVER_ERROR,"error.general.internal_server"),
    NOT_FOUND               (HttpStatus.NOT_FOUND,            "error.general.not_found"),
    BAD_REQUEST             (HttpStatus.BAD_REQUEST,          "error.general.bad_request"),
    SERVICE_UNAVAILABLE     (HttpStatus.SERVICE_UNAVAILABLE,  "error.general.service_unavailable");

    // ──────────────────────────────────────────────────────────────────────────

    private final HttpStatus httpStatus;
    private final String messageKey;

    ApiErrorCode(HttpStatus httpStatus, String messageKey) {
        this.httpStatus = httpStatus;
        this.messageKey = messageKey;
    }
}
