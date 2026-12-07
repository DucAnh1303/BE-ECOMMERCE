# CLAUDE.md

File này hướng dẫn Claude Code (claude.ai/code) khi làm việc với code trong repository này.

## Cấu trúc repository

Backend của ShopDA gồm năm project Gradle Spring Boot 3.5 / Java 21 **độc lập**. Không có build Gradle ở thư mục gốc, nên mọi lệnh Gradle phải chạy bên trong thư mục của từng service, bằng `./gradlew` của chính service đó.

| Thư mục | Tên app | Port | Lưu trữ | Package gốc |
|---|---|---|---|---|
| `gateway` | GATEWAY-SERVICE | 8080 | — (WebFlux, Spring Cloud Gateway) | `be_service.gateway` |
| `be_service_auth` | AUTH-SERVICE | 8089 | PostgreSQL `auth_db` :5432 + Redis + Kafka (chỉ producer) | `web.com.auth` |
| `be_service_product` | PRODUCT-SERVICE | 8088 | MySQL `product_db` :3306 + Redis + Kafka | `com.service.product` |
| `be_service_order` | ORDER-SERVICE | 8087 | MySQL `order_db` :3307 + Redis + Kafka | `com.service.order` |
| `be_service_notice` | NOTICE-SERVICE | 8086 | Redis + Kafka (không có DB), STOMP WebSocket | `com.service.notice.notice` |

Frontend (React + Vite) nằm ở `../FE`, có hướng dẫn riêng trong `../FE/CLAUDE_FE.md`.

## Lệnh thường dùng

```bash
# Hạ tầng: Postgres, Redis, 2x MySQL, Kafka (KRaft), Kafka UI ở :8090
docker compose -f docker/docker-compose.yml up -d

# Theo từng service (cd vào thư mục service trước)
./gradlew build                 # biên dịch + test
./gradlew build -x test         # chỉ biên dịch
./gradlew bootRun               # chạy service
./gradlew test --tests 'web.com.auth.AuthenticationTests'            # chạy 1 class test
./gradlew test --tests 'web.com.auth.AuthenticationTests.someMethod' # chạy 1 method test

# Cặp khoá RSA cho auth — sinh 1 lần trên mỗi máy trước lần chạy auth đầu tiên (cả 2 file PEM đều bị gitignore)
be_service_auth/scripts/generate-rsa-keys.sh
```

**CI/CD (Jenkins local ở `localhost:9090`; port 8080 thuộc về gateway):**
- `Jenkinsfile` ở gốc repo dùng chung cho các job `ShopDA/{all,auth,product,order,notice,gateway}`; tên job quyết định service.
- Các service build song song và độc lập. Mỗi service chạy từ thư mục riêng `~/shopda-deploy/<service>`, quản lý bằng `ci/scripts/service.sh`.
- Chi tiết: `ci/jenkins/README.md`.

Không có cấu hình lint, và test rất ít (chỉ smoke test khởi động Spring context). Swagger UI ở `/swagger-ui`, OpenAPI JSON ở `/api-docs` trên các service auth, product và order. Từ máy host kết nối Kafka qua `localhost:9094`; từ bên trong container dùng `kafka:9092`.

## Tiêu chuẩn phát triển

Mọi code mới phải theo các file chuẩn trong `.claude/rules/`. Các file không có `paths` luôn được nạp; `persistence.md` và `kafka-events.md` chỉ nạp khi làm việc với file khớp đường dẫn.

| File | Nội dung |
|---|---|
| `api-design.md` | URL, method, status code, DTO, phân trang, versioning, Swagger |
| `security.md` | Phân quyền, chống IDOR, validate input, secrets, logging |
| `error-handling.md` | Enum mã lỗi, exception, `ErrorResponse`, i18n |
| `code-conventions.md` | Phân lớp, package, đặt tên, Lombok, style, test |
| `persistence.md` | Entity, repository, transaction, chống race condition |
| `kafka-events.md` | Topic, cấu trúc event, producer/consumer idempotent |

Quy trình:
- Tạo chức năng hoặc API: dùng skill `/new-api`.
- Kiểm tra lại code: dùng skill `/api-review`.

Code cũ lệch chuẩn được liệt kê ở cuối từng file rule. **Không bắt chước, và không tự refactor nếu user chưa yêu cầu.**

## Kiến trúc

**Định tuyến.** Eureka đã bị gỡ; phần cấu hình Eureka còn bị comment là code thừa. Thay vào đó, `gateway/src/main/resources/application.yaml` khai báo các instance discovery tĩnh kiểu `simple`, có thể ghi đè bằng biến môi trường `*_HOST`/`*_PORT`. `StaticLoadBalancerConfig` ánh xạ các path sau tới `lb://<APP-NAME>`:
- `/api/v1/auth/**` và `/api/v1/user/**` → auth
- `/api/v1/product/**` → product
- `/api/v1/order/**` → order
- `/ws/notice/**` → notice

Khi thêm một prefix path cấp cao mới, bắt buộc phải thêm route tương ứng ở đây.

**Auth / JWT.**
- AUTH-SERVICE ký token RS256 bằng `keys/private_key.pem` và công khai public key tại `GET /api/v1/auth/.well-known/jwks.json`. Mỗi token có claim `aud` liệt kê các service được phép gọi (ORDER, PRODUCT, NOTICE).
- Mọi service khác tự verify token; gateway không xác thực. Code verify là một bộ class gần như giống hệt nhau được copy vào từng service (`config/jwt` hoặc `config/security`):
  - `JwksPublicKeyProvider` lấy public key từ JWKS.
  - `JwtTokenVerifier` kiểm tra issuer, audience = `jwt.service` của chính service, và độ lệch đồng hồ (clock skew).
  - `TokenBlacklistChecker` từ chối token đã logout (key Redis có prefix `blacklist:`).
  - `JwtAuthenticationFilter` chạy các bước kiểm tra trên cho mỗi request.
  - `UserHeaderRequestWrapper` ghi đè các header `X-User-*` bằng giá trị lấy từ claim đã verify.

  Thay đổi logic JWT thường phải lặp lại ở cả product, order và notice.
- Controller lấy danh tính người gọi qua `@RequestHeader("X-User-Id")`… Các header này đáng tin chỉ nhờ có wrapper ở trên.

**Saga đặt hàng (choreography qua Kafka).** Tên topic và chính sách retry/DLQ được định nghĩa trong `be_service_order/.../config/KafkaConfig.java`:
1. Order tạo đơn và publish `order.created`.
2. Product (`ProductKafkaConsumer` → `StockService`) giữ hàng trong kho, rồi publish `order.stock.reserved` hoặc `order.stock.failed`.
3. Order consume kết quả giữ hàng, rồi publish `order.payment.success` hoặc `order.payment.failed`.
4. Product consume `order.payment.failed` để hoàn lại số hàng đã giữ.
5. Notice (`OrderEventNotificationListener`) consume mọi topic của saga và đẩy message STOMP riêng cho từng user. Message nào không có `userId` sẽ bị bỏ qua.

Cơ chế saga:
- Message dùng key là `orderId`, gửi dạng JSON **không có type header**. Mỗi service giữ bản copy riêng của các DTO event (`event/`, `kafka/event/`) hoặc parse thành `Map`/chuỗi thô.
- Khi đổi cấu trúc một event, phải cập nhật mọi bản copy ở cả phía producer và consumer.
- Consumer của order dùng manual ack (`MANUAL_IMMEDIATE`), retry 3 lần cách nhau 2s, sau đó đẩy message vào `order.dlq`.
- Tên topic được hard-code dạng chuỗi trong product và notice, nên phải luôn khớp với `KafkaConfig`.

**Duyệt tài khoản người bán (auth → notice qua Kafka).**
- Trạng thái tài khoản nằm ở cột `tb_user.status` (enum `UserStatus`): `ACTIVE`, `PENDING_APPROVAL`, `REJECTED`. Giá trị `null` là bản ghi cũ (trước khi có tính năng) và được coi là `ACTIVE` qua `UserEntity.getEffectiveStatus()`. Các cột liên quan: `assigned_approver_id`, `reviewed_by`, `reviewed_at`, `reject_reason`.
- `SELLER_VENDOR` tự đăng ký (`POST /api/v1/user`) → `PENDING_APPROVAL`. Nếu ADMIN tạo hộ tài khoản (request có token ADMIN) hoặc `app.vendor-approval.enabled=false` → `ACTIVE` ngay. Logic nằm trong `VendorApprovalService.initialStatus`.
- Chặn đăng nhập: `AuthService.login` (sau khi kiểm tra mật khẩu) và `refresh` gọi `VendorApprovalService.assertCanLogin`, ném `ApiException` với:
  - `ACCOUNT_PENDING_APPROVAL` (403) — tài khoản đang chờ xác nhận.
  - `ACCOUNT_REJECTED` (403) — đã bị từ chối, yêu cầu liên hệ admin.

  Thông tin thêm nằm trong `ErrorResponse.data`: `accountStatus`, `userName`, `supportContact`, `rejectReason`, `submittedAt`/`reviewedAt`. Message i18n ở các key `error.auth.account_*` và `error.vendor.*`.
- API cho ADMIN (`UserController`; phải khai báo trong `SecurityConfig` **trước** các rule `permitAll` của `/api/v1/user/*`):
  - `GET /api/v1/user/vendor-approvals?status=&page=&size=` — bỏ trống `status` sẽ lấy `PENDING_APPROVAL` + `REJECTED`.
  - `PUT /api/v1/user/{id}/approve` — từ `PENDING_APPROVAL` hoặc `REJECTED` → `ACTIVE`.
  - `PUT /api/v1/user/{id}/reject`, body `{ "reason": "..." }` (tối đa 500 ký tự) — chỉ từ `PENDING_APPROVAL`. Sai trạng thái → `INVALID_APPROVAL_STATE` (409).
- Người nhận thông báo, theo thứ tự ưu tiên:
  1. ADMIN được vendor chỉ định qua `approverUserName` lúc đăng ký (không tồn tại hoặc không phải ADMIN thì bỏ qua).
  2. `app.vendor-approval.default-approver-ids` (env `VENDOR_APPROVAL_DEFAULT_APPROVER_IDS`, ví dụ `1,5`).
  3. Toàn bộ tài khoản có role ADMIN.
- Sự kiện: `VendorApprovalEvent` (`VENDOR_REGISTERED` / `VENDOR_APPROVED` / `VENDOR_REJECTED`) được `VendorApprovalEventPublisher` gửi **sau khi transaction commit** lên topic `auth.vendor.approval` (key = `vendorId`, value là chuỗi JSON, không type header). Lỗi Kafka chỉ ghi log, không làm hỏng đăng ký/duyệt; producer có `max.block.ms=5000`.
- Notice: `VendorApprovalNotificationListener` parse JSON và gửi cho từng người trong `recipientIds` qua `/user/queue/vendor-approval` (business `VENDOR_APPROVAL`, chỉ ADMIN subscribe được), đồng thời bản sao vào `/user/queue/notifications`. Notice không lưu thông báo, ADMIN đang offline sẽ bỏ lỡ; danh sách chờ duyệt lấy qua REST là nguồn chính xác.
- Khi đổi cấu trúc event, phải sửa cả `web.com.auth.event.VendorApprovalEvent` lẫn listener bên notice.
- Cấu hình (`app.vendor-approval.*` trong yaml của auth): `enabled`, `default-approver-ids`, `topic`, `support-contact` (env `VENDOR_APPROVAL_SUPPORT_CONTACT`).

**Khác.**
- Product và order bật OpenFeign với `url` tĩnh lấy từ `app.*-service.url`. `FeignClientInterceptor` của product chuyển tiếp header auth của người gọi.
- Việc tạo đơn bị giới hạn tốc độ bởi rate limiter `orderCreate` của Resilience4j.
- Auth và product có message i18n trong `resources/i18n/messages_{vi,en}.properties` (chọn theo header `Accept-Language`, mặc định tiếng Anh).
- Schema được quản lý bằng JPA `ddl-auto: update`; không có migration. Dữ liệu mẫu của product ở `resources/sql/data.sql`.
- `logging.file.path` = `${LOG_BASE_DIR:${user.home}/Documents/ShopDA/Log_BE}/<Service>_Logs`. Chạy từ IDE thì log vào `~/Documents/ShopDA/Log_BE`. Jenkins (`service.sh`) đặt `LOG_BASE_DIR=~/shopda-deploy/logs`, vì macOS chặn process nền ghi vào `~/Documents` (lỗi "Operation not permitted"). **Không** hard-code đường dẫn tuyệt đối dưới `~/Documents`, `~/Desktop` hay `~/Downloads`.
- Comment trong code và log message chủ yếu bằng tiếng Việt.
