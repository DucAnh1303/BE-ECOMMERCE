package web.com.auth.exception;

import lombok.Getter;

import java.util.Map;

/**
 * Custom runtime exception sử dụng xuyên suốt ứng dụng.
 * Ném ra với một {@link ApiErrorCode} để GlobalExceptionHandler tự động
 * resolve HTTP status và message đa ngôn ngữ.
 */
@Getter
public class ApiException extends RuntimeException {

    private final ApiErrorCode errorCode;

    /** Dữ liệu bổ sung trả về cho client trong {@code ErrorResponse.data} (nullable). */
    private final Map<String, Object> data;

    public ApiException(ApiErrorCode errorCode) {
        super(errorCode.getMessageKey());
        this.errorCode = errorCode;
        this.data = null;
    }

    public ApiException(ApiErrorCode errorCode, String detail) {
        super(detail);
        this.errorCode = errorCode;
        this.data = null;
    }

    public ApiException(ApiErrorCode errorCode, Map<String, Object> data) {
        super(errorCode.getMessageKey());
        this.errorCode = errorCode;
        this.data = data;
    }
}
