# Tiêu chuẩn bảo mật

Đọc file này trước khi thêm hoặc sửa endpoint, filter, cấu hình hay bất kỳ chỗ nào chạm tới dữ liệu người dùng.

## 1. Xác thực & phân quyền

- **Mặc định là chặn.** `anyRequest().authenticated()` phải luôn là rule cuối cùng trong `SecurityConfig`. Endpoint public phải được liệt kê tường minh, và chỉ đúng method + path cần thiết.
- Mỗi endpoint mới phải xác định rõ **một** trong ba mức, ghi trong mô tả PR hoặc phần tóm tắt cho user:
  1. Public (`permitAll`): chỉ dành cho dữ liệu công khai như xem sản phẩm, login, đăng ký, JWKS.
  2. Authenticated: mọi user đã đăng nhập, cộng với kiểm tra ownership trong service.
  3. Theo role: có `@PreAuthorize` **và** rule tương ứng trong `SecurityConfig`. Rule cụ thể phải khai báo **trước** rule wildcard `permitAll`.
- Role hiện có: `ADMIN`, `USER`, `SELLER_VENDOR`, `MANAGER` (`RoleEnum`).
  - Ở product, order và notice, authority có tiền tố `ROLE_`, nên dùng `hasRole('ADMIN')`.
  - Ở auth dùng `hasAnyAuthority('ADMIN', 'ROLE_ADMIN')` (giữ như code hiện tại).
- **Chống IDOR** (bắt buộc với mọi resource có chủ sở hữu):
  - Service nhận `callerId` từ `X-User-Id` và kiểm tra `entity.getUserId().equals(callerId)`, trừ khi caller là ADMIN.
  - Vi phạm thì trả `404 NOT_FOUND`, để không lộ là resource tồn tại. Chỉ trả `403 ACCESS_DENIED` khi resource vốn đã công khai.
  - **Không bao giờ** lấy `userId` để xác định chủ sở hữu từ body, query hay path do client gửi.
- Danh tính chỉ lấy từ header `X-User-*` đã được `UserHeaderRequestWrapper` ghi đè. Không tự parse JWT trong controller hay service.
- Token/phiên chỉ lưu Redis có TTL (xem CLAUDE.md → Auth). Kiểm tra blacklist lỗi Redis thì cho qua (ưu tiên khả dụng); thao tác ghi phiên (login/refresh/logout) lỗi Redis thì trả 503, không cấp token.
- 401 phải có `error` cụ thể (`TOKEN_EXPIRED`, `TOKEN_REVOKED`, `INVALID_TOKEN`...) và không chứa message gốc của exception.
- Thay đổi logic JWT (`JwtTokenVerifier`, `JwtAuthenticationFilter`, `TokenBlacklistChecker`, `JwksPublicKeyProvider`, `UserHeaderRequestWrapper`) phải được lặp lại ở **cả** product, order và notice. Gateway không xác thực.
- Endpoint `/internal/**` (service gọi service):
  - Không route qua gateway.
  - Vẫn phải yêu cầu JWT, hoặc service token có `aud` đúng, hoặc tối thiểu là shared secret header đọc từ env (notice: `X-Internal-Token` = `INTERNAL_API_TOKEN`, so sánh constant-time).
  - Không được `permitAll`.
- Webhook từ bên ngoài (cổng thanh toán): phải verify chữ ký HMAC hoặc secret, kiểm tra timestamp chống replay và xử lý idempotent theo `transactionId`.

## 2. Dữ liệu đầu vào

- Mọi input phải được validate (Bean Validation và kiểm tra nghiệp vụ trong service).
  - Chuỗi luôn có `@Size(max)`.
  - Số luôn có `@Min`/`@Positive` khi hợp lý.
  - Collection có `@Size(max)` để chống payload khổng lồ.
- Truy vấn:
  - Chỉ dùng Spring Data derived query, JPQL hoặc Criteria **có tham số**.
  - **Cấm** nối chuỗi vào câu `@Query`/native SQL.
  - Pattern `LIKE`: escape `%`, `_` và `\` trước khi bọc `%...%`.
- `sort`/`orderBy`: chỉ nhận giá trị nằm trong whitelist.
- Upload file:
  - Giới hạn dung lượng (`spring.servlet.multipart.max-file-size`).
  - Whitelist content-type và extension, có kiểm tra magic bytes nếu được.
  - Tự sinh tên file ở server (UUID). Không dùng tên file client gửi để ghép path.
- Không deserialize kiểu đa hình từ input (không bật Jackson default typing).
- Mass-assignment: request DTO không chứa `id`, `userId`, `status`, `role`, `price` đã tính… (xem `api-design.md` §3).

## 3. Dữ liệu đầu ra

- Không bao giờ trả `password`, password hash, refresh token, `private key`, hay thông tin nội bộ của user khác (email, phone) cho người không có quyền.
- Response DTO phải liệt kê field **tường minh**. Không serialize entity.
- Lỗi 500 chỉ trả message chung đã i18n. Không trả `ex.getMessage()`, stack trace, tên bảng hay câu SQL.

## 4. Secrets & cấu hình

- Secret (mật khẩu DB, key, token, webhook secret) trong `application.yaml` viết `${ENV_NAME}` **không có default**. Giá trị dev đặt ở `application-local.yaml` (profile `local`). **Không** commit secret thật; mẫu env ở `docker/.env.example`, `ci/env/*.env.example`.
- CORS: chỉ whitelist qua `app.cors.allowed-origins` (env `APP_CORS_ALLOWED_ORIGINS`). Không dùng `"*"` cùng `allowCredentials(true)`.
- Actuator chỉ expose `health`, không `show-details`.
- **Không** đọc, in ra, sửa hay commit `**/keys/private_key.pem`. Cặp khoá sinh bằng `be_service_auth/scripts/generate-rsa-keys.sh`.
- Không đưa secret vào log, exception message, Swagger example hay event Kafka.

## 5. Logging

- Dùng `@Slf4j` (đa số code đang dùng). Log có tham số: `log.info("... orderId={}", id)`. Không nối chuỗi.
- **Cấm log**: token (access/refresh), header `Authorization`, mật khẩu, OTP, số thẻ, toàn bộ request body có chứa dữ liệu cá nhân.
- Có thể log: `userId`, `orderId`, mã lỗi, URI.
- Mức log:
  - `warn` cho lỗi nghiệp vụ / 4xx.
  - `error` (kèm exception) cho lỗi 5xx.
  - `info` cho mốc nghiệp vụ.
  - `debug` cho chi tiết.

## 6. Chống lạm dụng

- Endpoint nhạy cảm cần rate limit bằng Resilience4j `RateLimiter` (xem `orderCreate` trong order), trả 429 `RATE_LIMIT_EXCEEDED`. Gồm: login, đăng ký, tạo đơn, thanh toán, gửi OTP.
- Giới hạn kích thước page (`size ≤ 100`) và số phần tử trong mảng request.

## 7. Phụ thuộc giữa các service

- Hiện không có HTTP đồng bộ giữa các service nghiệp vụ (đã gỡ Feign). Nếu thêm client HTTP thì phải đặt timeout và chuyển tiếp header auth. Lỗi của service phụ thuộc thì map sang `503 SERVICE_UNAVAILABLE`, không để lộ 500 gốc.
- Không tin dữ liệu giá, tồn kho do client gửi. Server phải lấy lại từ nguồn (product-service) trước khi tính tiền.

## Lỗ hổng đã biết trong code hiện tại (đừng nhân bản, chỉ sửa khi user yêu cầu)

- `POST /api/v1/order/{orderId}/confirm-payment` không verify chữ ký webhook.
- `OrderCreateRequest` vẫn nhận `unitPrice` do client gửi ("giá đã thấy"). Product kiểm tra lại với `proPrice` khi giữ hàng (`PRICE_CHANGED`), nên không tính sai tiền; giữ nguyên bước kiểm tra này khi sửa saga.
- `UserCreateRequest.role` do client gửi. Service chỉ cho `USER`/`SELLER_VENDOR` (ADMIN tạo hộ mới được role khác), giữ nguyên ràng buộc đó khi sửa `UserService`.
