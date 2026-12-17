package com.service.product.common.error;

import org.springframework.http.HttpStatus;

import lombok.Getter;

/**
 * Mã lỗi ổn định của product-service. {@code name()} là trường {@code error} trả cho FE;
 * {@code messageKey} được dịch theo {@code Accept-Language} (i18n/messages_{vi,en}.properties).
 * Không đổi tên mã đã phát hành.
 */
@Getter
public enum ErrorCode {

    // ─── PRODUCT ───────────────────────────────────────────────────────────────
    PRODUCT_NOT_FOUND       (HttpStatus.NOT_FOUND,             "error.product.not_found"),
    PRODUCT_ALREADY_EXISTS  (HttpStatus.CONFLICT,              "error.product.already_exists"),
    PRODUCT_TOO_MANY_IMAGES (HttpStatus.BAD_REQUEST,           "error.product.too_many_images"),

    // ─── CATEGORY ──────────────────────────────────────────────────────────────
    CATEGORY_NOT_FOUND      (HttpStatus.NOT_FOUND,             "error.category.not_found"),
    CATEGORY_ALREADY_EXISTS (HttpStatus.CONFLICT,              "error.category.already_exists"),
    CATEGORY_IN_USE         (HttpStatus.CONFLICT,              "error.category.in_use"),

    // ─── IMAGE ─────────────────────────────────────────────────────────────────
    IMAGE_NOT_FOUND         (HttpStatus.NOT_FOUND,             "error.image.not_found"),
    IMAGE_REQUIRED          (HttpStatus.BAD_REQUEST,           "error.image.required"),
    IMAGE_INVALID_TYPE      (HttpStatus.BAD_REQUEST,           "error.image.invalid_type"),
    IMAGE_TOO_LARGE         (HttpStatus.BAD_REQUEST,           "error.image.too_large"),

    // ─── COMMON ────────────────────────────────────────────────────────────────
    INVALID_REQUEST         (HttpStatus.BAD_REQUEST,           "error.common.invalid_request"),
    MALFORMED_REQUEST       (HttpStatus.BAD_REQUEST,           "error.common.malformed_request"),
    /** args: {0} = giá trị sort không hợp lệ */
    INVALID_SORT            (HttpStatus.BAD_REQUEST,           "error.common.invalid_sort"),
    UNAUTHORIZED            (HttpStatus.UNAUTHORIZED,          "error.common.unauthorized"),
    ACCESS_DENIED           (HttpStatus.FORBIDDEN,             "error.common.access_denied"),
    NOT_FOUND               (HttpStatus.NOT_FOUND,             "error.common.not_found"),
    METHOD_NOT_ALLOWED      (HttpStatus.METHOD_NOT_ALLOWED,    "error.common.method_not_allowed"),
    DATA_CONFLICT           (HttpStatus.CONFLICT,              "error.common.data_conflict"),
    SERVICE_UNAVAILABLE     (HttpStatus.SERVICE_UNAVAILABLE,   "error.common.service_unavailable"),
    INTERNAL_SERVER_ERROR   (HttpStatus.INTERNAL_SERVER_ERROR, "error.common.internal");

    private final HttpStatus httpStatus;
    private final String messageKey;

    ErrorCode(HttpStatus httpStatus, String messageKey) {
        this.httpStatus = httpStatus;
        this.messageKey = messageKey;
    }
}
