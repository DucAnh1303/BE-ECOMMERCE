package web.com.auth.common.error;

import java.util.Map;

import lombok.Getter;

/**
 * Lỗi nghiệp vụ có mã. {@code detail} (message của exception) chỉ dùng để log, không trả về client;
 * client nhận message i18n của {@link ErrorCode#getMessageKey()} với {@code args}.
 * <ul>
 *   <li>{@code field}: lỗi gắn với một ô nhập (trả trong {@code ErrorResponse.fields}).</li>
 *   <li>{@code data}: ngữ cảnh có cấu trúc (trả trong {@code ErrorResponse.data}).</li>
 * </ul>
 */
@Getter
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;
    private final transient Object[] args;
    private final String field;
    private final transient Map<String, Object> data;

    public BusinessException(ErrorCode errorCode) {
        this(errorCode, errorCode.name(), null, null, null);
    }

    public BusinessException(ErrorCode errorCode, String detail) {
        this(errorCode, detail, null, null, null);
    }

    public BusinessException(ErrorCode errorCode, Map<String, Object> data) {
        this(errorCode, errorCode.name(), null, null, data);
    }

    private BusinessException(ErrorCode errorCode, String detail, Object[] args, String field,
                              Map<String, Object> data) {
        super(detail);
        this.errorCode = errorCode;
        this.args = args;
        this.field = field;
        this.data = data;
    }

    public static BusinessException withArgs(ErrorCode errorCode, Object... args) {
        return new BusinessException(errorCode, errorCode.name(), args, null, null);
    }

    /** Lỗi của một ô nhập, ví dụ {@code forField(EMAIL_ALREADY_EXISTS, "email")}. */
    public static BusinessException forField(ErrorCode errorCode, String field) {
        return new BusinessException(errorCode, errorCode.name() + " field=" + field, null, field, null);
    }
}
