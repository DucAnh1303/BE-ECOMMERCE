---
name: new-api
description: Quy trình chuẩn để tạo mới hoặc mở rộng một chức năng REST API (endpoint, CRUD, hành động nghiệp vụ) trong backend ShopDA. Dùng khi user yêu cầu "tạo API", "thêm endpoint", "làm chức năng ...", "CRUD cho ..." ở auth, product, order hoặc notice.
---

# Tạo chức năng REST API theo chuẩn ShopDA

Làm **theo đúng thứ tự** dưới đây. Mọi quy tắc chi tiết nằm trong `.claude/rules/`: `api-design.md`, `security.md`, `error-handling.md`, `code-conventions.md`, `persistence.md`, `kafka-events.md`.

## Bước 0 — Chốt yêu cầu (trước khi viết code)

Xác định và ghi ngắn gọn cho user. Chỉ hỏi những gì không suy ra được từ yêu cầu hoặc code:

1. **Service** chứa chức năng: auth, product, order hay notice.
2. **Bảng endpoint**: method, path, mức quyền (public / authenticated + ownership / role), status thành công, và các mã lỗi.
3. **Dữ liệu**: entity mới hay sửa entity cũ, field nào, ràng buộc gì.
4. **Tác động liên service**: có cần Kafka event, Feign call, route gateway mới (khi có prefix cấp cao mới) hay thông báo notice không.
5. **Tương thích**: có phá contract FE hiện tại không.

## Bước 1 — Đọc code mẫu cùng service

- Đọc một controller, service và DTO có sẵn của **chính service đó**. Đọc `common/error/` và `common/paging/` để biết enum lỗi, exception và class phân trang (`PageQuery`/`PageResponse`).
- Đọc `SecurityConfig` của service.

## Bước 2 — Entity & Repository (nếu có dữ liệu mới)

- Entity theo `persistence.md`: `tb_xxx`, kế thừa `BaseEntity`, `EnumType.STRING`, dùng `Long` cho tiền và ID, chỉ lưu ID khi tham chiếu xuyên service.
- Repository: `JpaRepository<XxxEntity, Long>`. Query danh sách trả `Page<T>`, query có ownership dùng dạng `findByIdAndUserId`.

## Bước 3 — DTO

- `XxxCreateRequest` / `XxxUpdateRequest`:
  - Bean Validation đầy đủ (chuỗi có `@Size(max)`).
  - **Không** có `id`, `userId`, `status`, các field tiền đã tính.
- `XxxSearch extends PageQuery`: các filter tường minh.
- `XxxResponse`: liệt kê field tường minh, kèm `static from(XxxEntity)`.

## Bước 4 — Mã lỗi & i18n

- Thêm mã vào enum lỗi của service, đúng nhóm và đúng `HttpStatus`.
- Auth/product: thêm key vào **cả** `messages_vi.properties` và `messages_en.properties`.

## Bước 5 — Service

- `@Service @RequiredArgsConstructor @Slf4j`.
- `@Transactional(readOnly = true)` cho đọc, `@Transactional` cho ghi.
- Nhận `callerId` (và role nếu cần) làm tham số. **Kiểm tra ownership** cho resource có chủ: sai chủ thì ném lỗi `NOT_FOUND`.
- Kiểm tra trạng thái trước khi chuyển trạng thái. Sai trạng thái → 409.
- Kiểm tra trùng (unique) → 409.
- Gửi Kafka event **sau commit** (nếu có).

## Bước 6 — Controller

- Path, method và status theo `api-design.md` (201 + `Location` cho tạo mới, 204 cho xoá).
- `@Valid` trên `@RequestBody` và trên object search.
- `@PreAuthorize` cho endpoint theo role.
- `@Tag`, `@Operation`, và `@Parameter(hidden = true)` cho các header `X-User-*`.
- Javadoc ghi `METHOD /path` và ai được gọi.
- Không có logic nghiệp vụ, không try/catch.

## Bước 7 — Security & routing

- Cập nhật `SecurityConfig`:
  - Rule cụ thể đặt **trước** wildcard.
  - Chỉ `permitAll` khi thật sự công khai.
  - `anyRequest().authenticated()` vẫn là rule cuối cùng.
- Prefix cấp cao mới → thêm route ở gateway.
- Đổi logic JWT → lặp lại ở product, order và notice.

## Bước 8 — Kiểm tra

1. `cd <service> && ./gradlew build -x test`. Phải pass. Báo lỗi thật nếu fail.
2. Nếu có test liên quan hoặc vừa viết test: `./gradlew test --tests '<FQCN>'`.
3. Đi qua checklist của skill `api-review` cho phần diff vừa viết, rồi sửa các mục chưa đạt.

## Bước 9 — Báo cáo cho user

Kết thúc bằng:

- **Bảng endpoint**: method, path, quyền, status thành công, mã lỗi.
- Ví dụ request/response JSON cho endpoint chính.
- File đã thay đổi.
- Việc user cần làm thêm: SQL thủ công (nếu đổi schema), env mới, cập nhật FE, khởi động lại service nào.
- Code cũ lệch chuẩn gặp phải nhưng **không** sửa (nếu có).
