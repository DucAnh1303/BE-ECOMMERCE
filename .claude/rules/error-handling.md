# Tiêu chuẩn xử lý lỗi & i18n

## 1. Cơ chế chung

Mỗi service có ba thành phần xử lý lỗi trong package `exception/`. Phải dùng đúng bộ class của service đó, **không** tạo thêm bộ exception mới:

| Service | Enum mã lỗi | Exception | Response |
|---|---|---|---|
| auth | `ApiErrorCode` | `ApiException` (có thêm `data`), `UserValidationException` | `ErrorResponse` (có `fields`, `data`) |
| product | `GenerateErrorCode` | `GenerateException` | `ErrorResponse` (có `fields`) |
| order | `OrderErrorCode` | `OrderException` | `ErrorResponse` (có `fields`) |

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

## 2. Quy tắc

- Lỗi nghiệp vụ **luôn** ném exception có mã lỗi. Không `return null`, không trả `ResponseEntity.badRequest()` thủ công, không trả body kiểu `{success:false}`.
- Không ném `RuntimeException`, `IllegalArgumentException` hay `ResponseStatusException` trần cho lỗi nghiệp vụ.
- Không bắt `Exception` rồi nuốt mất. Chỉ catch khi thực sự xử lý được (retry, fallback, map sang mã lỗi khác). Khi re-throw thì giữ `cause`.
- Không try/catch trong controller.
- Thêm mã lỗi mới:
  1. Thêm hằng vào enum, đặt trong đúng nhóm (`// ─── PRODUCT ───`), dạng `UPPER_SNAKE`, đi kèm `HttpStatus` đúng theo bảng ở `api-design.md` §2.
  2. Auth/product: tham số thứ hai là **message key** `error.<domain>.<snake_case>`. Thêm key vào **cả** `i18n/messages_vi.properties` và `messages_en.properties`.
  3. Order (chưa có i18n): tham số thứ hai là message tiếng Việt, theo đúng cách hiện tại.
- Tham số `detail` của exception chỉ dùng cho log (`super(detail)`), không trả về client. Không đặt dữ liệu nhạy cảm vào đó.
- Exception mới của thư viện cần map riêng (ví dụ `RequestNotPermitted`, `FeignException`, `DataIntegrityViolationException`, `HttpMessageNotReadableException`, `MissingRequestHeaderException`, `MethodArgumentTypeMismatchException`) thì thêm `@ExceptionHandler` vào `GlobalExceptionHandler` của service, trả mã 4xx/503 phù hợp thay vì rơi xuống 500.

## 3. Validation message

- `GlobalExceptionHandler` lấy `FieldError#getDefaultMessage()` để trả về.
- Hiện **chưa** service nào đăng ký `LocalValidatorFactoryBean` gắn `MessageSource`, nên message dạng `{error.xxx}` trong annotation sẽ **không** được dịch. Vì vậy:
  - Ghi message trực tiếp trong annotation, theo ngôn ngữ đang dùng của service (order đang dùng tiếng Việt).
  - Muốn i18n cho validation thì đăng ký validator trong `MessageConfig`, sau đó mới dùng `{key}`. Làm việc này như một thay đổi riêng.

## 4. i18n

- File: `src/main/resources/i18n/messages_{vi,en}.properties` (auth, product). Mặc định tiếng Anh.
- Key: `error.<domain>.<snake_case>`, ví dụ `error.review.not_found`. Thông báo không phải lỗi dùng `msg.<domain>.<snake_case>`.
- Hai file phải có **cùng tập key**. File `.properties` đọc theo UTF-8 (đã cấu hình trong `MessageConfig`), nên viết tiếng Việt có dấu bình thường.
