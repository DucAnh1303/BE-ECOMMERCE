package com.service.order.common.error;

import org.springframework.http.HttpStatus;

import lombok.Getter;

/**
 * Mã lỗi ổn định của order-service. {@code name()} là trường {@code error} trả cho FE;
 * {@code messageKey} được dịch theo {@code Accept-Language} (i18n/messages_{vi,en}.properties).
 * Không đổi tên mã đã phát hành.
 */
@Getter
public enum ErrorCode {

    // ─── ORDER ─────────────────────────────────────────────────────────────────
    ORDER_NOT_FOUND           (HttpStatus.NOT_FOUND,             "error.order.not_found"),
    ORDER_ALREADY_COMPLETED   (HttpStatus.CONFLICT,              "error.order.already_completed"),
    /** args: {0} = trạng thái hiện tại */
    ORDER_INVALID_STATUS      (HttpStatus.CONFLICT,              "error.order.invalid_status"),
    ORDER_RESERVATION_PENDING (HttpStatus.CONFLICT,              "error.order.reservation_pending"),
    ORDER_EXPIRED             (HttpStatus.CONFLICT,              "error.order.expired"),
    ORDER_SELLER_NOT_ALLOWED  (HttpStatus.FORBIDDEN,             "error.order.seller_not_allowed"),

    // ─── COMMON ────────────────────────────────────────────────────────────────
    INVALID_REQUEST           (HttpStatus.BAD_REQUEST,           "error.common.invalid_request"),
    MALFORMED_REQUEST         (HttpStatus.BAD_REQUEST,           "error.common.malformed_request"),
    /** args: {0} = giá trị sort không hợp lệ */
    INVALID_SORT              (HttpStatus.BAD_REQUEST,           "error.common.invalid_sort"),
    UNAUTHORIZED              (HttpStatus.UNAUTHORIZED,          "error.common.unauthorized"),
    ACCESS_DENIED             (HttpStatus.FORBIDDEN,             "error.common.access_denied"),
    NOT_FOUND                 (HttpStatus.NOT_FOUND,             "error.common.not_found"),
    METHOD_NOT_ALLOWED        (HttpStatus.METHOD_NOT_ALLOWED,    "error.common.method_not_allowed"),
    DATA_CONFLICT             (HttpStatus.CONFLICT,              "error.common.data_conflict"),
    RATE_LIMIT_EXCEEDED       (HttpStatus.TOO_MANY_REQUESTS,     "error.common.rate_limit_exceeded"),
    SERVICE_UNAVAILABLE       (HttpStatus.SERVICE_UNAVAILABLE,   "error.common.service_unavailable"),
    INTERNAL_SERVER_ERROR     (HttpStatus.INTERNAL_SERVER_ERROR, "error.common.internal");

    private final HttpStatus httpStatus;
    private final String messageKey;

    ErrorCode(HttpStatus httpStatus, String messageKey) {
        this.httpStatus = httpStatus;
        this.messageKey = messageKey;
    }
}
