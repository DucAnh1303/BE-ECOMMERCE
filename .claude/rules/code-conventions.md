# Quy ước code (Java 21 / Spring Boot 3.5)

## 1. Nguyên tắc chung khi Claude viết code

- **Theo đúng service đang sửa.** Mỗi service có package gốc, tên class lỗi và class phân trang riêng (xem bảng ở `CLAUDE.md` và `error-handling.md`). Không import chéo giữa các service, không tạo module dùng chung.
- **Phạm vi hẹp.** Chỉ sửa những gì task yêu cầu. Gặp code cũ lệch chuẩn thì ghi chú cho user, **không** tự refactor nếu chưa được yêu cầu.
- Không thêm dependency Gradle mới nếu chưa hỏi user.
- Sau khi sửa, chạy `./gradlew build -x test` (hoặc `./gradlew build`) **trong thư mục service** và báo kết quả thật.

## 2. Phân lớp

```
controller  →  service  →  repository  →  entity
     ↑             ↓
  request/response DTO     (kafka producer/consumer, feign client)
```

- **Controller**: chỉ ánh xạ HTTP. Gọi đúng 1 method service cho mỗi endpoint.
- **Service**: chứa logic nghiệp vụ, transaction, kiểm tra ownership, chuyển entity ↔ DTO, ném exception có mã lỗi.
- **Repository**: interface `JpaRepository<Entity, Long>`. Không chứa logic.
- Không được: controller gọi repository; entity bị trả ra controller; service A tiêm repository thuộc domain B mà bỏ qua service B. Trường hợp đọc đơn giản thì chấp nhận được.
- Kafka consumer chỉ parse message rồi gọi service. Logic nằm ở service.

## 3. Package (theo domain, mọi service cùng một bố cục)

```
<package gốc>/
├── common/
│   ├── error/        ErrorCode, BusinessException, ErrorResponse, GlobalExceptionHandler
│   ├── i18n/         MessageConfig (MessageSource + LocaleResolver + validator dịch {validation.*})
│   ├── paging/       PageQuery (request), PageResponse (record)
│   ├── persistence/  BaseEntity, LikePatterns (product) — auth có BaseEntity riêng
│   └── web/          Caller (order, product): danh tính lấy từ X-User-*
├── config/           security/jwt, kafka, swagger, properties
├── messaging/        SagaTopics, event/, outbox/, idempotency/ (order, product)
└── <domain>/         vd. order, product, category, image, stock, auth, user, vendorapproval, notification
    ├── api/              <Domain>Controller, request/, response/
    ├── application/      <Domain>Service, job/sweeper, @ConfigurationProperties của domain
    ├── domain/           <Domain>Entity, enum
    └── infrastructure/   <Domain>Repository, kafka/ (producer/consumer của domain)
```

| Service | Package gốc | Domain hiện có |
|---|---|---|
| auth | `web.com.auth` | `auth`, `user`, `vendorapproval` |
| product | `com.service.product` | `product`, `category`, `image`, `stock` |
| order | `com.service.order` | `order` |
| notice | `com.service.notice.notice` | `notification` (+ `security`, `websocket`) |

Thêm domain mới thì tạo thư mục `<domain>/` với bốn tầng trên. Không tạo cấu trúc package kiểu khác.

## 4. Đặt tên

| Loại | Quy ước | Ví dụ |
|---|---|---|
| Controller | `<Domain>Controller` | `ReviewController` |
| Service | `<Domain>Service` (class cụ thể, không cần interface trừ khi có nhiều implementation) | `ReviewService` |
| Repository | `<Domain>Repository` | `ReviewRepository` |
| Entity | `<Domain>Entity`, bảng `tb_<snake_case>` | `ReviewEntity` → `tb_review` |
| Request | `<Domain>CreateRequest`, `<Domain>UpdateRequest`, `<Domain>Search` | |
| Response | `<Domain>Response` (hoặc `<Domain>Dto` nếu module đang dùng) | |
| Enum | `<Domain><Concept>`, giá trị `UPPER_SNAKE` | `OrderStatus.STOCK_RESERVED` |
| Kafka event | `<Domain><PastTense>Event` | `OrderCreatedEvent` |
| Method service | động từ + danh từ: `create`, `update`, `delete`, `getById`, `search`, `approve` | |
| Hằng số | `UPPER_SNAKE` trong `final class` hoặc trong enum | |

## 5. Lombok & DTO

- Inject dependency qua constructor: `@RequiredArgsConstructor` + field `private final`. **Không** dùng `@Autowired` trên field.
- Entity: `@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder`. **Không** dùng `@Data` trên entity, vì `equals`/`hashCode`/`toString` gây lỗi với lazy loading và quan hệ hai chiều.
- DTO:
  - Request: `@Getter @Setter` hoặc `@Data`.
  - Response: `@Getter @Builder @NoArgsConstructor @AllArgsConstructor`.
  - Được dùng `record` cho DTO bất biến mới.
- Chuyển entity → DTO bằng static factory trong DTO (`public static XxxResponse from(XxxEntity e)`), giống `UserDto.from` và `OrderResponse.from`. Không dùng MapStruct (chưa có trong dependency).
- Không dùng `Optional` làm field hay tham số. Chỉ dùng làm kiểu trả về của repository/service.

## 6. Style

- Java 21: được dùng `record`, `switch` expression, `var` (khi kiểu đã rõ ràng), text block.
- So sánh enum bằng `==`. So sánh `Long` bằng `Objects.equals`/`.equals`, **không** dùng `==`.
- Thời gian: `LocalDateTime` cho cột entity (theo `BaseEntity`), `Instant` cho timestamp trong lỗi và event. Không dùng `java.util.Date`.
- Logger: `@Slf4j`. Tiền tố log theo module, ví dụ `log.info("[Order] ...")`.
- Comment và log viết bằng **tiếng Việt** (theo quy ước repo). Tên biến, class, method viết bằng tiếng Anh.
- Javadoc trên method controller ghi `METHOD /path` và ai được gọi, giống `UserController`.
- Không để code chết hay code comment-out trong code mới.

## 7. Cấu hình

- Thuộc tính mới đặt dưới `app.<feature>.*` trong `application.yaml`, đọc qua class `@ConfigurationProperties` (ví dụ `VendorApprovalProperties`). Giá trị dùng `${ENV_NAME:default}`.
- Không hard-code URL, port hay secret trong Java.

## 8. Test

- Test hiện rất ít (chỉ smoke test context). Logic nghiệp vụ mới, nhất là chuyển trạng thái, kiểm tra quyền và tính tiền, nên có unit test service (JUnit 5 + Mockito) trong `src/test/java/<package gốc>/...`.
- Endpoint mới nên có test `@WebMvcTest` cho các trường hợp: 2xx, 400 (validation), 401/403 (quyền), 404.
- Chạy test: `./gradlew test --tests '<FQCN>'` trong thư mục service.
