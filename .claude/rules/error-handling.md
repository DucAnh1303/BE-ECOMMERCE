# Tiêu chuẩn xử lý lỗi & i18n

## 1. Cơ chế chung

Mỗi service có ba thành phần xử lý lỗi trong package `common/error/`. Phải dùng đúng bộ class của service đó, **không** tạo thêm bộ exception mới:

| Service | Enum mã lỗi | Exception | Response |
|---|---|---|---|
| auth | `ErrorCode` | `BusinessException` (có `data`, `forField`) | `ErrorResponse` (có `fields`, `data`) |
| product | `ErrorCode` | `BusinessException` | `ErrorResponse` (có `fields`) |
| order | `ErrorCode` | `BusinessException` | `ErrorResponse` (có `fields`) |

Cả ba nằm trong `common/error/` của từng service (cùng tên class nhưng là bản copy riêng, không import chéo).

Luồng xử lý: service ném `XxxException(XxxErrorCode.CODE)`, sau đó `GlobalExceptionHandler` (`@RestControllerAdvice`) resolve HTTP status và message i18n theo `Accept-Language`, rồi trả về `ErrorResponse`:

```json
{
  "timestamp": "2026-12-07T10:00:00Z",
  "status": 409,
  "error": "INVALID_APPROVAL_STATE",
  "message": "Tài khoản không ở trạng thái cho phép thao tác này",
  "fields": { "reason": "..." },
  "data":   { "accountStatus": "REJECTED" }
}
```

- `error` là **tên enum**, một mã ổn định để FE dùng trong `switch`. Không đổi tên mã đã phát hành.
- `fields` chỉ xuất hiện khi lỗi validation (map tên field sang message).
- `data` chứa ngữ cảnh bổ sung có cấu trúc (hiện mới có ở auth).
- Lỗi gắn với một ô nhập (vd. mật khẩu hiện tại sai) dùng `BusinessException.forField(code, "field")` (auth) để FE hiện cạnh ô đó.

## 2. Quy tắc

- Lỗi nghiệp vụ **luôn** ném exception có mã lỗi. Không `return null`, không trả `ResponseEntity.badRequest()` thủ công, không trả body kiểu `{success:false}`.
- Không ném `RuntimeException`, `IllegalArgumentException` hay `ResponseStatusException` trần cho lỗi nghiệp vụ.
- Không bắt `Exception` rồi nuốt mất. Chỉ catch khi thực sự xử lý được (retry, fallback, map sang mã lỗi khác). Khi re-throw thì giữ `cause`.
- Không try/catch trong controller.
- Thêm mã lỗi mới:
  1. Thêm hằng vào enum, đặt trong đúng nhóm (`// ─── PRODUCT ───`), dạng `UPPER_SNAKE`, đi kèm `HttpStatus` đúng theo bảng ở `api-design.md` §2.
  2. Tham số thứ hai là **message key** `error.<domain>.<snake_case>` (lỗi chung: `error.common.*` ở order/product, `error.general.*` ở auth). Thêm key vào **cả** `i18n/messages_vi.properties` và `messages_en.properties`.
  3. Message có tham số dùng `{0}`, ném bằng `BusinessException.withArgs(code, args...)`.
- Tham số `detail` của exception chỉ dùng cho log (`super(detail)`), không trả về client. Không đặt dữ liệu nhạy cảm vào đó.
- Exception mới của thư viện cần map riêng (ví dụ `RequestNotPermitted`, `FeignException`, `DataIntegrityViolationException`, `HttpMessageNotReadableException`, `MissingRequestHeaderException`, `MethodArgumentTypeMismatchException`) thì thêm `@ExceptionHandler` vào `GlobalExceptionHandler` của service, trả mã 4xx/503 phù hợp thay vì rơi xuống 500.

## 3. Validation message

- `MessageConfig` đăng ký `LocalValidatorFactoryBean` gắn `MessageSource`, nên annotation dùng key: `@NotBlank(message = "{validation.not_blank}")`, `@Size(max = 255, message = "{validation.size_max}")`. Placeholder của annotation (`{max}`, `{min}`, `{value}`) được điền tự động.
- Key validation chung: `validation.not_null`, `not_blank`, `size_max`, `min`, `max`, `positive`... Regex riêng có key riêng (`validation.email`, `validation.phone`, `validation.password`).
- `GlobalExceptionHandler` trả `fields` = `{ tênField: message đã dịch }` theo `Accept-Language`.
- **Không** ghi message cứng (tiếng Việt/Anh) trong annotation.

## 4. i18n

- File: `src/main/resources/i18n/messages_{vi,en}.properties` (auth, product, order). Mặc định tiếng Anh; không fallback theo locale của máy chủ.
- Key: `error.<domain>.<snake_case>`, ví dụ `error.review.not_found`. Thông báo không phải lỗi dùng `msg.<domain>.<snake_case>`.
- Hai file phải có **cùng tập key**. File `.properties` đọc theo UTF-8 (đã cấu hình trong `MessageConfig`), nên viết tiếng Việt có dấu bình thường.
