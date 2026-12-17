package com.service.product.common.error;

import java.util.Map;

import lombok.Getter;

/**
 * Lỗi nghiệp vụ có mã. {@code detail} (message của exception) chỉ dùng để log, không trả về client;
 * client nhận message i18n của {@link ErrorCode#getMessageKey()} với {@code args}.
 */
@Getter
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;
    private final transient Object[] args;
    private final transient Map<String, Object> data;

    public BusinessException(ErrorCode errorCode) {
        this(errorCode, errorCode.name(), null, null);
    }

    public BusinessException(ErrorCode errorCode, String detail) {
        this(errorCode, detail, null, null);
    }

    public BusinessException(ErrorCode errorCode, String detail, Object[] args, Map<String, Object> data) {
        super(detail);
        this.errorCode = errorCode;
        this.args = args;
        this.data = data;
    }

    /** Lỗi có tham số cho message i18n, ví dụ {@code withArgs(ORDER_INVALID_STATUS, status)}. */
    public static BusinessException withArgs(ErrorCode errorCode, Object... args) {
        return new BusinessException(errorCode, errorCode.name(), args, null);
    }
}
