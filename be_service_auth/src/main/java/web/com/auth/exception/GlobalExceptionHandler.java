package web.com.auth.exception;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Global exception handler cho toàn bộ ứng dụng.
 */
@Log4j2
@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {

    private final MessageSource messageSource;

    @ExceptionHandler(UserValidationException.class)
    public ResponseEntity<ErrorResponse> handleUserValidationException(UserValidationException ex,
                                                                       Locale locale,
                                                                       HttpServletRequest request) {
        ApiErrorCode code = ex.getErrorCode();
        String message = (ex.getCustomMessage() != null && !ex.getCustomMessage().isBlank())
                ? ex.getCustomMessage()
                : resolveMessage(code.getMessageKey(), locale);

        log.warn("[USER_VALIDATION: {}] {} – field={}: {}", code.name(), request.getRequestURI(), ex.getField(), message);

        ErrorResponse body = ErrorResponse.builder()
                .timestamp(Instant.now())
                .status(code.getHttpStatus().value())
                .error(code.name())
                .message(message)
                .fields(ex.getField() != null ? Map.of(ex.getField(), message) : null)
                .build();

        return ResponseEntity.status(code.getHttpStatus()).body(body);
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> handleApiException(ApiException ex,
                                                            Locale locale,
                                                            HttpServletRequest request) {
        ApiErrorCode code = ex.getErrorCode();
        String message = resolveMessage(code.getMessageKey(), locale);

        log.warn("[{}] {} – {}", code.name(), request.getRequestURI(), message);

        ErrorResponse body = ErrorResponse.builder()
                .timestamp(Instant.now())
                .status(code.getHttpStatus().value())
                .error(code.name())
                .message(message)
                .data(ex.getData())
                .build();
        return ResponseEntity.status(code.getHttpStatus()).body(body);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex,
                                                          Locale locale,
                                                          HttpServletRequest request) {
        Map<String, String> fields = ex.getBindingResult().getFieldErrors().stream()
                .collect(Collectors.toMap(
                        FieldError::getField,
                        fe -> fe.getDefaultMessage() != null ? fe.getDefaultMessage() : "invalid",
                        (first, second) -> first
                ));

        String firstFieldMsg = fields.values().stream().findFirst().orElse(null);
        String message = firstFieldMsg != null
                ? firstFieldMsg
                : resolveMessage(ApiErrorCode.INVALID_REQUEST.getMessageKey(), locale);
        log.warn("[VALIDATION] {} – fields: {}", request.getRequestURI(), fields);

        ErrorResponse body = ErrorResponse.builder()
                .timestamp(Instant.now())
                .status(HttpStatus.BAD_REQUEST.value())
                .error(ApiErrorCode.INVALID_REQUEST.name())
                .message(message)
                .fields(fields)
                .build();

        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuthenticationException(AuthenticationException ex,
                                                                       Locale locale,
                                                                       HttpServletRequest request) {
        String message = resolveMessage(ApiErrorCode.UNAUTHORIZED.getMessageKey(), locale);
        log.warn("[UNAUTHORIZED] {} – {}", request.getRequestURI(), ex.getMessage());

        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(buildError(HttpStatus.UNAUTHORIZED, ApiErrorCode.UNAUTHORIZED.name(), message));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDeniedException(AccessDeniedException ex,
                                                                     Locale locale,
                                                                     HttpServletRequest request) {
        String message = resolveMessage(ApiErrorCode.ACCESS_DENIED.getMessageKey(), locale);
        log.warn("[ACCESS_DENIED] {} – {}", request.getRequestURI(), ex.getMessage());

        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(buildError(HttpStatus.FORBIDDEN, ApiErrorCode.ACCESS_DENIED.name(), message));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGeneral(Exception ex,
                                                       Locale locale,
                                                       HttpServletRequest request) {
        String message = resolveMessage(ApiErrorCode.INTERNAL_SERVER_ERROR.getMessageKey(), locale);
        log.error("[INTERNAL] {} – {}", request.getRequestURI(), ex.getMessage(), ex);

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(buildError(HttpStatus.INTERNAL_SERVER_ERROR,
                        ApiErrorCode.INTERNAL_SERVER_ERROR.name(), message));
    }

    private String resolveMessage(String key, Locale locale) {
        return messageSource.getMessage(key, null, key, locale);
    }

    private ErrorResponse buildError(HttpStatus status, String error, String message) {
        return ErrorResponse.builder()
                .timestamp(Instant.now())
                .status(status.value())
                .error(error)
                .message(message)
                .build();
    }
}
