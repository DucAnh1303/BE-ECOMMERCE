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
cp -n docker/.env.example docker/.env   # lần đầu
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
- **Phiên đăng nhập chỉ nằm trên Redis**, tự hết hạn theo TTL, không lưu DB (`AuthSessionStore`, `TokenBlacklistService`):

  | Key | Giá trị | TTL |
  |---|---|---|
  | `refresh:<jti>` | username | thời gian còn lại của refresh token |
  | `refresh_used:<jti>` | username | refresh đã xoay vòng (để phát hiện dùng lại) |
  | `user_refresh:<username>` | jti refresh hiện tại | như refresh |
  | `active_token:<username>` | jti access hiện tại | như access |
  | `blacklist:<jti>` | `revoked` | thời gian còn lại của access token |

  - Mỗi user một phiên: login thu hồi access + refresh cũ.
  - `/refresh` xoay vòng (GETDEL nguyên tử). Dùng lại refresh đã xoay → thu hồi cả phiên, 401 `REFRESH_TOKEN_REUSED`. Refresh đã bị logout/thay thế → `TOKEN_REVOKED`; hết hạn → `REFRESH_TOKEN_EXPIRED`.
  - `/logout` là `permitAll` (token có thể đã hết hạn): blacklist access tới khi hết hạn, xoá refresh.
  - Redis lỗi: login/refresh/logout trả 503; kiểm tra blacklist ở các service thì cho qua (fail-open).
  - Thời hạn: `JWT_ACCESS_EXP`, `JWT_REFRESH_EXP` (ms, mặc định 1h / 3h).
  - Bảng cũ `ath_refresh_table` không còn dùng; xoá tay: `DROP TABLE IF EXISTS ath_refresh_table;` (auth_db).
- 401 luôn có `error`: `TOKEN_EXPIRED` (FE refresh một lần rồi gửi lại), `TOKEN_REVOKED`/`INVALID_TOKEN`/`REFRESH_TOKEN_*` (FE đăng xuất, về trang login). Auth trả qua `JwtAuthErrorEntryPoint`; order/product qua `JwtAuthenticationFilter`. FE chỉ refresh ở `refreshSession()` (`FE/src/api/gatewayClient.js`), có khoá giữa các tab, vì refresh token chỉ dùng được một lần.

**Saga đặt hàng (choreography qua Kafka).** Tên topic nằm ở `messaging/SagaTopics` của **từng** service (order là nguồn chuẩn; product và notice giữ bản copy cùng tên class — đổi tên phải sửa cả ba).

| Topic | Từ → đến | Ý nghĩa |
|---|---|---|
| `order.created` | order → product, notice | Đơn mới (`PENDING`), product giữ hàng |
| `order.stock.reserved` | product → order, notice | Giữ hàng xong → `STOCK_RESERVED`, order gán `reservedUntil` |
| `order.stock.failed` | product → order, notice | `reasonCode` `OUT_OF_STOCK`/`PRODUCT_NOT_FOUND`/`PRICE_CHANGED`/`INVALID_ORDER` + `reasonParams` → `STOCK_FAILED` |
| `order.payment.success` | order → product, notice | Đơn `COMPLETED`, product chốt reservation `CONFIRMED` |
| `order.payment.failed` | order → product, notice | `PAYMENT_FAILED`, product hoàn kho |
| `order.cancelled` | order → product, notice | User huỷ (kể cả lúc `PENDING`), product hoàn kho hoặc ghi `REJECTED` |
| `order.expired` | order → product, notice | Quá hạn giữ hàng / chờ product quá lâu → `EXPIRED`, product hoàn kho |
| `order.stock.released` | product → order, notice | Product tự thu hồi reservation quá hạn (lưới an toàn) → order `EXPIRED` |

Cơ chế (giữ đúng khi sửa saga):
- **Transactional outbox** (order, product): service **không** gửi Kafka trực tiếp. `OutboxService.enqueue(topic, aggregateId, event)` ghi `tb_outbox_event` trong cùng transaction nghiệp vụ (`Propagation.MANDATORY`), gắn `eventId` (UUID) + `occurredAt`. `OutboxPublisher` (`@Scheduled`, `app.outbox.poll-interval`) khoá lô bằng `SKIP LOCKED`, gửi đồng bộ qua `outboxKafkaTemplate` (value là chuỗi JSON), xong thì `SENT`; lỗi quá `app.outbox.max-attempts` thì `FAILED` (cần xử lý tay).
- **Idempotent consumer** (order, product): handler gọi `ProcessedEventService.markIfNew(eventId, topic)` trong cùng transaction (`tb_processed_event`); event trùng bị bỏ qua. Order vẫn kiểm tra state machine (`OrderStatus`) và khoá đơn `findByIdForUpdate` khi chuyển trạng thái.
- **Giữ hàng** (product, `StockService`): `tb_stock_reservation` unique theo `orderId` (RESERVED/CONFIRMED/RELEASED/EXPIRED/FAILED/REJECTED). Khoá sản phẩm `findAllByIdInForUpdate` (theo id tăng dần), kiểm tra giá (`unitPrice` trong event phải bằng `proPrice`) và tồn kho rồi mới trừ. Hoàn kho chỉ khi reservation đang `RESERVED`; release đến trước `order.created` thì ghi `REJECTED` để `order.created` đến sau không trừ kho.
- **Hết hạn (TTL)** bằng cột DB + job quét, không dùng Redis key-expiry: order `OrderExpiryJob` chuyển `EXPIRED` khi quá `reservedUntil` (`app.saga.reservation-ttl`, mặc định 15m) hoặc `PENDING` quá `app.saga.pending-timeout` (5m). Product `ReservationSweeper` tự hoàn kho sau `reservation-ttl + release-grace` (5m) và phát `order.stock.released`. `pay`/`confirm-payment` trên đơn `EXPIRED` → 409 `ORDER_EXPIRED`; cổng thanh toán báo thành công sau khi hết hạn → `refundRequired=true`, không mở lại đơn. Env: `SAGA_RESERVATION_TTL`, `SAGA_PENDING_TIMEOUT`, `SAGA_RELEASE_GRACE`, `SAGA_SWEEP_INTERVAL` (order và product phải cùng giá trị).
- `OrderResponse.failReason` là **mã** (`OUT_OF_STOCK`, `PRICE_CHANGED`, `RESERVATION_EXPIRED`, `STOCK_TIMEOUT`, `CANCELLED_BY_USER`, `PAYMENT_DECLINED`...) kèm `failParams`; FE tự diễn giải (`FE/src/services/orderStatus.js`).
- Message dùng key là `orderId`, JSON **không có type header**; mỗi service giữ bản copy DTO event riêng (`event/`, `kafka/event/`) hoặc parse `JsonNode` (notice). Đổi cấu trúc event phải sửa mọi bản copy.
- Consumer order/product: manual ack (`MANUAL_IMMEDIATE`), retry 3 lần × 2s rồi vào `order.dlq` / `product.dlq`.
- Notice (`OrderEventNotificationListener`) consume mọi topic trên và đẩy STOMP tới `/user/queue/order` hoặc `/user/queue/payment`; message không có `userId` bị bỏ qua.
- Giữ/hoàn kho **chỉ** qua saga. REST stock chỉ còn `POST /api/v1/product/stock/check` (chỉ đọc, cần đăng nhập).

**Duyệt tài khoản người bán (auth → notice qua Kafka).**
- Trạng thái tài khoản nằm ở cột `tb_user.status` (enum `UserStatus`): `ACTIVE`, `PENDING_APPROVAL`, `REJECTED`. Giá trị `null` là bản ghi cũ (trước khi có tính năng) và được coi là `ACTIVE` qua `UserEntity.getEffectiveStatus()`. Các cột liên quan: `assigned_approver_id`, `reviewed_by`, `reviewed_at`, `reject_reason`.
- `SELLER_VENDOR` tự đăng ký (`POST /api/v1/user`) → `PENDING_APPROVAL`. Nếu ADMIN tạo hộ tài khoản (request có token ADMIN) hoặc `app.vendor-approval.enabled=false` → `ACTIVE` ngay. Logic nằm trong `VendorApprovalService.initialStatus`.
- Chặn đăng nhập: `AuthService.login` (sau khi kiểm tra mật khẩu) và `refresh` gọi `VendorApprovalService.assertCanLogin`, ném `BusinessException` với:
  - `ACCOUNT_PENDING_APPROVAL` (403) — tài khoản đang chờ xác nhận.
  - `ACCOUNT_REJECTED` (403) — đã bị từ chối, yêu cầu liên hệ admin.

  Thông tin thêm nằm trong `ErrorResponse.data`: `accountStatus`, `userName`, `supportContact`, `rejectReason`, `submittedAt`/`reviewedAt`. Message i18n ở các key `error.auth.account_*` và `error.vendor.*`.
- API cho ADMIN (`VendorApprovalController`, `@PreAuthorize` ADMIN):
  - `GET /api/v1/user/vendor-approvals?status=&page=&size=` — bỏ trống `status` sẽ lấy `PENDING_APPROVAL` + `REJECTED`.
  - `POST /api/v1/user/{id}/approve` — từ `PENDING_APPROVAL` hoặc `REJECTED` → `ACTIVE`.
  - `POST /api/v1/user/{id}/reject`, body `{ "reason": "..." }` (tối đa 500 ký tự) — chỉ từ `PENDING_APPROVAL`. Sai trạng thái → `INVALID_APPROVAL_STATE` (409).
- Người nhận thông báo, theo thứ tự ưu tiên:
  1. ADMIN được vendor chỉ định qua `approverUserName` lúc đăng ký (không tồn tại hoặc không phải ADMIN thì bỏ qua).
  2. `app.vendor-approval.default-approver-ids` (env `VENDOR_APPROVAL_DEFAULT_APPROVER_IDS`, ví dụ `1,5`).
  3. Toàn bộ tài khoản có role ADMIN.
- Sự kiện: `VendorApprovalEvent` (`VENDOR_REGISTERED` / `VENDOR_APPROVED` / `VENDOR_REJECTED`) được `VendorApprovalEventPublisher` gửi **sau khi transaction commit** lên topic `auth.vendor.approval` (key = `vendorId`, value là chuỗi JSON, không type header). Lỗi Kafka chỉ ghi log, không làm hỏng đăng ký/duyệt; producer có `max.block.ms=5000`.
- Notice: `VendorApprovalNotificationListener` parse JSON và gửi cho từng người trong `recipientIds` qua `/user/queue/vendor-approval` (business `VENDOR_APPROVAL`, chỉ ADMIN subscribe được), đồng thời bản sao vào `/user/queue/notifications`. Notice không lưu thông báo, ADMIN đang offline sẽ bỏ lỡ; danh sách chờ duyệt lấy qua REST là nguồn chính xác.
- Khi đổi cấu trúc event, phải sửa cả `web.com.auth.event.VendorApprovalEvent` lẫn listener bên notice.
- Cấu hình (`app.vendor-approval.*` trong yaml của auth): `enabled`, `default-approver-ids`, `topic`, `support-contact` (env `VENDOR_APPROVAL_SUPPORT_CONTACT`).

**Cấu hình & secrets.**
- `application.yaml` **không** chứa secret: `DB_USERNAME`, `DB_PASSWORD`, `JWT_PRIVATE_KEY_LOCATION` (auth), `INTERNAL_API_TOKEN` (notice) bắt buộc qua env.
- Giá trị dev nằm ở `application-local.yaml` (profile `local`, là `spring.profiles.default` nên chạy từ IDE/`bootRun` tự dùng). Khớp `docker/.env.example`.
- Hạ tầng: `cp docker/.env.example docker/.env` (gitignore) rồi `docker compose -f docker/docker-compose.yml up -d`; compose báo lỗi nếu thiếu biến.
- CI/Jenkins: `ci/scripts/service.sh` đặt `SPRING_PROFILES_ACTIVE=prod` (nếu chưa có) và nạp `~/shopda-deploy/common.env` + `<service>/service.env`; `ci/scripts/infra.sh` nạp `~/shopda-deploy/infra.env` (không có thì `docker/.env`). Mẫu ở `ci/env/*.env.example`. Thiếu secret thì service từ chối khởi động.
- CORS: whitelist `app.cors.allowed-origins` (env `APP_CORS_ALLOWED_ORIGINS`, mặc định `http://localhost:5173`) ở gateway, auth, product, order; WebSocket notice dùng cùng env.
- `/internal/notice/**`: bắt buộc header `X-Internal-Token` = `INTERNAL_API_TOKEN` (`InternalTokenFilter`).
- Actuator chỉ expose `health` (không chi tiết).

**Cấu trúc code & contract (GĐ3).**
- Mỗi service tổ chức theo domain: `common/{error,i18n,paging,web}`, `config/`, `messaging/`, `<domain>/{api,application,domain,infrastructure}` (chi tiết `code-conventions.md` §3).
- Lỗi: `ErrorCode` + `BusinessException` + `ErrorResponse` ở `common/error` của **mọi** service; message và lỗi validation (`{validation.*}`) dịch theo `Accept-Language` (auth, product, order). FE gửi `Accept-Language` (mặc định `vi`) và hiển thị `message`; chỉ dùng `error` để rẽ nhánh.
- Phân trang: `PageQuery` (page ≥ 1, size ≤ 100, `sort=field,dir` theo whitelist → `INVALID_SORT`) và `PageResponse { total, page (từ 1), pageSize, totalPages, items }`.
- Endpoint chính:
  - Order: `POST /api/v1/order` (201), `GET /api/v1/order/me`, `GET /api/v1/order/{orderId}` (chủ đơn hoặc ADMIN, còn lại 404), `POST /{orderId}/pay|confirm-payment|cancel`. SELLER_VENDOR không được đặt hàng (403).
  - Product: `GET /api/v1/product?keyword&categoryId&page&size&sort`, `GET /api/v1/product/me?categoryId&keyword&page&size` (SELLER_VENDOR), `/categories` (trang), `/categories/me` (ADMIN), `POST /api/v1/product/images` (201).
  - User: `POST /api/v1/user` (đăng ký, public, không kèm ảnh), `GET|PUT /api/v1/user/me` (đổi mật khẩu cần `currentPassword`), `PUT /api/v1/user/me/avatar` (multipart `file`, JPEG/PNG/WEBP ≤ 2MB, chỉ chính chủ), `GET /api/v1/user/{userId}/avatar` (public, ảnh lưu ở `tb_user_avatar`, `tb_user.avatar` giữ URL kèm `?v=`), `GET /api/v1/user`, `GET /api/v1/user/{userId}` (ADMIN). Trước GĐ3 `PUT /api/v1/user/*` là `permitAll` (ai cũng sửa được tài khoản người khác) — đã đóng.
  - ADMIN **không** sửa hồ sơ/ảnh người khác, chỉ `PUT /api/v1/user/{userId}/password` (204) và `DELETE /api/v1/user/{userId}` (204). Không áp dụng cho ADMIN gốc (id=1); ADMIN cũng không tự xoá chính mình. Cả hai thu hồi phiên Redis của user đó. Xoá tài khoản không dọn dữ liệu ở product/order (chỉ lưu `userId`).

**Khác.**
- Không dùng Feign/HTTP đồng bộ giữa các service nghiệp vụ; giao tiếp qua Kafka. HTTP đồng bộ duy nhất là lấy JWKS từ auth.
- Việc tạo đơn bị giới hạn tốc độ bởi rate limiter `orderCreate` của Resilience4j.
- Auth và product có message i18n trong `resources/i18n/messages_{vi,en}.properties` (chọn theo header `Accept-Language`, mặc định tiếng Anh).
- Schema được quản lý bằng JPA `ddl-auto: update`; không có migration. Dữ liệu mẫu của product ở `resources/sql/data.sql`.
  - Cột enum mới dùng `@JdbcTypeCode(SqlTypes.VARCHAR)` (Hibernate mặc định tạo `ENUM(...)` trên MySQL, thêm giá trị mới sẽ lỗi).
  - DB order tạo trước saga mới: chạy tay `ALTER TABLE tb_order MODIFY status VARCHAR(50) NOT NULL;` (cột cũ là `ENUM`, thiếu `EXPIRED`).
  - DB product tạo trước khi mô tả sản phẩm thành LONGTEXT: chạy tay `ALTER TABLE tb_product MODIFY pro_des LONGTEXT NOT NULL;` (cột cũ là `TEXT`/`VARCHAR(255)`; kiểm tra trước là không có dòng nào `pro_des IS NULL`). Bảng ảnh `tb_product_image` (`product_id`, `sort_order`, `image_id`) do Hibernate tự tạo.
- `logging.file.path` = `${LOG_BASE_DIR:${user.home}/Documents/ShopDA/Log_BE}/<Service>_Logs`. Chạy từ IDE thì log vào `~/Documents/ShopDA/Log_BE`. Jenkins (`service.sh`) đặt `LOG_BASE_DIR=~/shopda-deploy/logs`, vì macOS chặn process nền ghi vào `~/Documents` (lỗi "Operation not permitted"). **Không** hard-code đường dẫn tuyệt đối dưới `~/Documents`, `~/Desktop` hay `~/Downloads`.
- Comment trong code và log message chủ yếu bằng tiếng Việt.
