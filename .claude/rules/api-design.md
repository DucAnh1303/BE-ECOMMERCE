# Tiêu chuẩn thiết kế REST API

Áp dụng cho **mọi endpoint mới hoặc endpoint đang sửa**. Endpoint cũ lệch chuẩn (xem cuối file) giữ nguyên để không phá FE, trừ khi user yêu cầu sửa.

## 1. URL

- Dạng chung: `/api/v{n}/{service-prefix}/{sub-resource}/{id}/{sub-resource}...`
- `service-prefix` cố định theo route của gateway: `auth`, `user`, `product`, `order`. Thêm prefix cấp cao mới thì **bắt buộc** thêm route trong `gateway/.../StaticLoadBalancerConfig` và `application.yaml` của gateway.
- Sub-resource: **danh từ số nhiều, kebab-case**, ví dụ `/api/v1/product/categories`, `/api/v1/product/images`, `/api/v1/user/vendor-approvals`.
- Path variable: camelCase, có hậu tố `Id`, ví dụ `{productId}`, `{orderId}`. Kiểu `Long`.
- **Không** đặt động từ CRUD vào URL (`/create`, `/update`, `/delete`, `/getAll`, `/list`). Dùng HTTP method.
- Hành động chuyển trạng thái không phải CRUD: `POST /{resource}/{id}/{action}` với `action` là động từ kebab-case, ví dụ `POST /api/v1/order/{orderId}/cancel`, `/pay`.
- Dữ liệu "của tôi": dùng `GET /{resource}/me` hoặc lọc bằng query trên collection. Không tạo thêm biến thể kiểu `/my-orders`.
- Endpoint chỉ cho service gọi service: `/internal/{service}/**`. Gateway **không** route các path này, và chúng vẫn phải có xác thực (xem `security.md`).
- Không có dấu `/` ở cuối. Query param viết camelCase.

## 2. HTTP method & status code

| Thao tác | Method | Thành công | Body trả về |
|---|---|---|---|
| Lấy danh sách | `GET /items` | 200 | `PageResponse<ItemResponse>` |
| Lấy chi tiết | `GET /items/{id}` | 200 | `ItemResponse` |
| Tạo mới | `POST /items` | **201** + header `Location: /api/v1/.../{id}` | `ItemResponse` |
| Thay toàn bộ | `PUT /items/{id}` | 200 | `ItemResponse` |
| Sửa một phần | `PATCH /items/{id}` | 200 | `ItemResponse` |
| Xoá | `DELETE /items/{id}` | **204** | không có body |
| Hành động | `POST /items/{id}/{action}` | 200 (hoặc 202 nếu xử lý bất đồng bộ) | `ItemResponse` |
| Xử lý bất đồng bộ (saga, job) | — | **202** | trạng thái hiện tại kèm `id` để client tra cứu lại |

Mã lỗi:

| Mã | Khi nào |
|---|---|
| 400 | Body/param sai định dạng, vi phạm validation |
| 401 | Thiếu token, token sai, hết hạn hoặc nằm trong blacklist |
| 403 | Đã xác thực nhưng không đủ quyền, hoặc trạng thái tài khoản không cho phép |
| 404 | Không tìm thấy resource. Cũng dùng khi resource thuộc user khác và không được để lộ là nó tồn tại |
| 409 | Trùng dữ liệu (unique), hoặc chuyển trạng thái không hợp lệ |
| 422 | Không dùng. Gom về 400 hoặc 409 |
| 429 | Vượt rate limit |
| 500 | Lỗi không lường trước. **Không** trả stack trace hay message của exception gốc |
| 503 | Service phụ thuộc (Feign, Kafka, Redis) không sẵn sàng |

- `GET`, `PUT`, `DELETE` phải **idempotent**. `DELETE` một resource đã xoá thì trả 404.
- Không trả 200 kèm `success=false`. Lỗi luôn đi qua exception → `GlobalExceptionHandler` → `ErrorResponse`.

## 3. Request / Response

- **Thành công**: trả thẳng DTO, không bọc envelope `{code, data}`. Đây là quy ước hiện tại và FE đang dựa vào nó.
- **Lỗi**: luôn trả `ErrorResponse` của service (`timestamp`, `status`, `error`, `message`, `fields?`, `data?`). Xem `error-handling.md`.
- JSON field dùng camelCase. Enum serialize thành chuỗi UPPER_SNAKE (`PENDING_APPROVAL`).
- Thời gian:
  - Theo chuẩn ISO-8601.
  - Field đặt tên `createTime`/`updateTime` cho thống nhất với `BaseEntity`. Field khác dùng hậu tố `...At` (`reviewedAt`, `paidAt`).
  - Mốc thời gian tuyệt đối mới thì dùng `Instant`.
- Tiền: kiểu `Long`, đơn vị nhỏ nhất (VND). **Không** dùng `double`/`float`.
- ID: kiểu `Long`. Không lộ ID nội bộ của hệ khác (transaction id cổng thanh toán…) trừ khi cần.
- Class request và response **tách riêng**:
  - `XxxCreateRequest`, `XxxUpdateRequest`, `XxxSearch` (extends class page request của service).
  - `XxxResponse` (hoặc `XxxDto` để thống nhất với module đang dùng `Dto`).
  - **Không** nhận entity làm `@RequestBody` và không trả entity ra ngoài.
  - **Không** dùng chung một DTO cho cả input lẫn output.
- Request DTO **không** chứa các field mà server phải tự quyết: `id`, `userId`/`ownerId`, `status`, `role`, `createTime`, các field tiền đã tính (`totalAmount`, `subtotal`). Để vậy là tránh mass-assignment.
- Mọi `@RequestBody` phải có `@Valid`, và field của request DTO phải có Bean Validation (`@NotNull`, `@NotBlank`, `@Size(max=…)`, `@Min`, `@Positive`, `@Email`, `@Pattern`…). Field chuỗi luôn phải có `@Size(max)`.

## 4. Phân trang, lọc, sắp xếp

- Query: `page` (bắt đầu từ **1**, mặc định 1), `size` (mặc định 20, **tối đa 100**, ép trần ở server). Lấy từ `BasePageRequest` (auth) / `PageRequestDto` (product). Service chưa có thì copy class này.
- Response: `{ "total", "page", "pageSize", "items" }` (`BasePageResponse` / `PageResponseDto`).
  - Code mới **phải** lấy `total` từ `Page#getTotalElements()` của Spring Data, không lấy `items.size()`.
  - Cần sửa class page dùng chung thì hỏi user trước, vì FE đang đọc các field này.
- Lọc bằng query param tường minh (`status`, `categoryId`, `keyword`). Không nhận JPQL, SQL hay tên cột tuỳ ý.
- Sắp xếp: `sort=field,asc|desc`. `field` phải nằm trong **whitelist** map sang tên thuộc tính entity, field lạ thì trả 400.
- Endpoint trả danh sách có thể lớn thì **bắt buộc** phân trang. Không trả `List<T>` vô hạn.

## 5. Header

- Danh tính người gọi **chỉ** lấy qua `@RequestHeader("X-User-Id")`, `X-User-Name`, `X-User-Roles`. Các header này do `UserHeaderRequestWrapper` ghi đè sau khi verify JWT. Đừng đọc chúng ở endpoint `permitAll` mà không xử lý trường hợp `null`.
- `Accept-Language: vi|en` để chọn message i18n.
- Thao tác tạo tiền/đơn hàng có thể bị retry: nên hỗ trợ `Idempotency-Key`, lưu kết quả trong Redis với TTL.

## 6. Versioning & tương thích

- Breaking change (đổi tên hoặc xoá field, đổi kiểu, đổi nghĩa, đổi status code) → tạo `/api/v2/...` hoặc hỏi user. Thêm field optional thì không phải breaking change.
- Khi đổi contract API, nhắc user cập nhật FE (`../FE`).

## 7. Tài liệu (springdoc)

Endpoint mới phải có:
- `@Tag(name = "...")` ở controller.
- `@Operation(summary = "...")` ở từng method.
- `@ApiResponse` cho các mã lỗi chính (400/401/403/404/409).
- `@Parameter(hidden = true)` cho các header `X-User-*`.

Swagger UI ở `/swagger-ui`.

## 8. Mẫu controller

```java
@Slf4j
@RestController
@RequestMapping("/api/v1/product/reviews")
@RequiredArgsConstructor
@Tag(name = "Product Review")
public class ReviewController {

    private final ReviewService reviewService;

    @GetMapping
    @Operation(summary = "Danh sách review (phân trang)")
    public ResponseEntity<PageResponseDto<ReviewResponse>> search(@Valid ReviewSearch search) {
        return ResponseEntity.ok(reviewService.search(search));
    }

    @PostMapping
    @PreAuthorize("hasRole('USER')")
    @Operation(summary = "Tạo review")
    public ResponseEntity<ReviewResponse> create(
            @Parameter(hidden = true) @RequestHeader("X-User-Id") Long userId,
            @Valid @RequestBody ReviewCreateRequest request) {
        ReviewResponse body = reviewService.create(userId, request);
        URI location = URI.create("/api/v1/product/reviews/" + body.getReviewId());
        return ResponseEntity.created(location).body(body);
    }

    @DeleteMapping("/{reviewId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> delete(@Parameter(hidden = true) @RequestHeader("X-User-Id") Long userId,
                                       @PathVariable Long reviewId) {
        reviewService.delete(userId, reviewId);   // service tự kiểm tra ownership
        return ResponseEntity.noContent().build();
    }
}
```

Controller chỉ làm 4 việc: nhận input, validate, gọi service, map ra `ResponseEntity`. **Không** đặt logic nghiệp vụ, truy vấn repository hay try/catch ở controller.

## Code cũ lệch chuẩn (KHÔNG bắt chước)

- `POST /api/v1/order/create` (đúng ra là `POST /api/v1/order`), `GET /api/v1/order/my-orders`, `GET /api/v1/user/detail`, `GET /api/v1/product/category/{categoryId}` (đúng ra là query `?categoryId=`).
- `StockController`:
  - `POST /reserve` và `/stock-reserved` là hai path trùng chức năng.
  - Trả 400 kèm body là response thành công.
- `PUT /api/v1/user/{id}/approve|reject`: chuyển trạng thái nhưng dùng PUT.
- `ProductController` dùng `ProductDto` làm cả request lẫn response, và không có `@Valid`.
- `UserRequest` không có Bean Validation (đang validate thủ công trong service), và nhận cả `role` từ client.
- `BasePageResponse`/`PageResponseDto`:
  - `total = items.size()`, sai khi có nhiều trang.
  - `page` trả về bắt đầu từ 0, trong khi request bắt đầu từ 1.
- `GET /api/v1/order/{orderId}` không kiểm tra đơn có thuộc người gọi hay không.
