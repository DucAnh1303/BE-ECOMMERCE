package web.com.auth.exception;

import lombok.Getter;

/**
 * Custom Exception chuyên biệt để xử lý các case validate thông tin User
 * (validUserName, validEmail, validPhone, validPassword...).
 */
@Getter
public class UserValidationException extends RuntimeException {

    private final ApiErrorCode errorCode;
    private final String field;
    private final String customMessage;

    public UserValidationException(ApiErrorCode errorCode, String field) {
        super(errorCode.getMessageKey());
        this.errorCode = errorCode;
        this.field = field;
        this.customMessage = null;
    }

    public UserValidationException(ApiErrorCode errorCode, String field, String customMessage) {
        super(customMessage);
        this.errorCode = errorCode;
        this.field = field;
        this.customMessage = customMessage;
    }
}
