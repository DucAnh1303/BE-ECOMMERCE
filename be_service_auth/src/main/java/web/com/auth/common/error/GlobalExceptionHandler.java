package web.com.auth.common.error;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import org.springframework.context.MessageSource;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Chuyển mọi exception thành {@link ErrorResponse} với message i18n theo {@code Accept-Language}.
 * Không trả message gốc của exception, stack trace hay SQL ra client.
 */
@Slf4j
@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {

    private final MessageSource messageSource;

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusiness(BusinessException ex, Locale locale, HttpServletRequest req) {
        ErrorCode code = ex.getErrorCode();
        log.warn("[{}] {} – {}", code.name(), req.getRequestURI(), ex.getMessage());
        Map<String, String> fields = ex.getField() == null ? null
                : Map.of(ex.getField(), resolve(code.getMessageKey(), ex.getArgs(), locale));
        return build(code, locale, ex.getArgs(), fields, ex.getData());
    }

    @ExceptionHandler(BindException.class)
    public ResponseEntity<ErrorResponse> handleValidation(BindException ex, Locale locale, HttpServletRequest req) {
        Map<String, String> fields = new LinkedHashMap<>();
        for (FieldError fe : ex.getBindingResult().getFieldErrors()) {
            fields.putIfAbsent(fe.getField(), fe.getDefaultMessage() != null ? fe.getDefaultMessage() : "invalid");
        }
        log.warn("[VALIDATION] {} – fields={}", req.getRequestURI(), fields.keySet());
        return build(ErrorCode.INVALID_REQUEST, locale, null, fields, null);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ErrorResponse> handleMethodValidation(HandlerMethodValidationException ex, Locale locale,
                                                                HttpServletRequest req) {
        log.warn("[VALIDATION] {} – {}", req.getRequestURI(), ex.getMessage());
        return build(ErrorCode.INVALID_REQUEST, locale, null, null, null);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class, MissingRequestHeaderException.class})
    public ResponseEntity<ErrorResponse> handleMalformed(Exception ex, Locale locale, HttpServletRequest req) {
        log.warn("[MALFORMED_REQUEST] {} – {}", req.getRequestURI(), ex.getClass().getSimpleName());
        return build(ErrorCode.MALFORMED_REQUEST, locale, null, null, null);
    }

    /** Vượt spring.servlet.multipart.max-file-size (chỉ có upload ảnh đại diện) */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> handleUploadTooLarge(MaxUploadSizeExceededException ex, Locale locale,
                                                              HttpServletRequest req) {
        log.warn("[AVATAR_TOO_LARGE] {}", req.getRequestURI());
        return build(ErrorCode.AVATAR_TOO_LARGE, locale, null, null, null);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException ex, Locale locale, HttpServletRequest req) {
        log.warn("[ACCESS_DENIED] {}", req.getRequestURI());
        return build(ErrorCode.ACCESS_DENIED, locale, null, null, null);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleConflict(DataIntegrityViolationException ex, Locale locale,
                                                        HttpServletRequest req) {
        log.warn("[DATA_CONFLICT] {} – {}", req.getRequestURI(), ex.getMostSpecificCause().getClass().getSimpleName());
        return build(ErrorCode.DATA_CONFLICT, locale, null, null, null);
    }

    @ExceptionHandler({DataAccessResourceFailureException.class, CannotCreateTransactionException.class,
            QueryTimeoutException.class, PessimisticLockingFailureException.class})
    public ResponseEntity<ErrorResponse> handleUnavailable(Exception ex, Locale locale, HttpServletRequest req) {
        log.error("[SERVICE_UNAVAILABLE] {}", req.getRequestURI(), ex);
        return build(ErrorCode.SERVICE_UNAVAILABLE, locale, null, null, null);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResource(NoResourceFoundException ex, Locale locale) {
        return build(ErrorCode.NOT_FOUND, locale, null, null, null);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethod(HttpRequestMethodNotSupportedException ex, Locale locale) {
        return build(ErrorCode.METHOD_NOT_ALLOWED, locale, null, null, null);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGeneral(Exception ex, Locale locale, HttpServletRequest req) {
        log.error("[INTERNAL] {}", req.getRequestURI(), ex);
        return build(ErrorCode.INTERNAL_SERVER_ERROR, locale, null, null, null);
    }

    private ResponseEntity<ErrorResponse> build(ErrorCode code, Locale locale, Object[] args,
                                                Map<String, String> fields, Map<String, Object> data) {
        String message = resolve(code.getMessageKey(), args, locale);
        return ResponseEntity.status(code.getHttpStatus()).body(ErrorResponse.builder()
                .timestamp(Instant.now())
                .status(code.getHttpStatus().value())
                .error(code.name())
                .message(message)
                .fields(fields)
                .data(data)
                .build());
    }

    private String resolve(String key, Object[] args, Locale locale) {
        return messageSource.getMessage(key, args, key, locale);
    }
}
