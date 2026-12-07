---
name: api-review
description: Checklist kiểm tra code REST API của backend ShopDA theo tiêu chuẩn dự án (thiết kế API, bảo mật, xử lý lỗi, persistence, Kafka). Dùng sau khi viết hoặc sửa endpoint, hoặc khi user yêu cầu "review API", "kiểm tra chuẩn", "audit endpoint".
---

# Review REST API theo chuẩn ShopDA

## Phạm vi

- Mặc định review diff hiện tại (`git diff` + `git diff --staged`, kèm file mới chưa track).
- Nếu user chỉ định file, controller hay service thì review đúng phạm vi đó.
- Đọc đầy đủ controller, service, DTO, entity, `SecurityConfig` và enum lỗi liên quan trước khi kết luận.

## Checklist

Đánh dấu ✅ / ❌ / N/A cho từng mục. Với mỗi ❌ ghi `file:line`, lý do và cách sửa.

### A. Thiết kế API (`rules/api-design.md`)
- [ ] Path là `/api/v1/<prefix>/<danh-từ-số-nhiều-kebab>`, không có động từ CRUD. Hành động dùng dạng `POST /{id}/{action}`.
- [ ] Đúng method. `POST` tạo mới trả 201 + `Location`, `DELETE` trả 204, xử lý async trả 202.
- [ ] Request và response DTO tách riêng. Không lộ entity ra ngoài. Request không chứa `id`/`userId`/`status`/giá tiền đã tính.
- [ ] `@Valid` trên mọi `@RequestBody`. Mọi field có ràng buộc, chuỗi có `@Size(max)`.
- [ ] Danh sách có phân trang (`size ≤ 100`), `total` lấy từ `getTotalElements()`, `sort` đi qua whitelist.
- [ ] Tiền dùng `Long`, enum là chuỗi, thời gian theo ISO-8601.
- [ ] Có annotation springdoc (`@Tag`, `@Operation`) và header `X-User-*` được ẩn.
- [ ] Không phá contract FE. Nếu phá thì đã báo hoặc đã tạo version mới.

### B. Bảo mật (`rules/security.md`)
- [ ] Mức quyền của từng endpoint rõ ràng. `SecurityConfig` khớp với `@PreAuthorize`. Rule cụ thể đặt trước wildcard.
- [ ] Không có `permitAll` thừa. `anyRequest().authenticated()` vẫn là rule cuối.
- [ ] Có kiểm tra ownership (chống IDOR). `userId` lấy từ `X-User-Id`, không lấy từ body/query.
- [ ] Không nối chuỗi SQL/JPQL. Pattern `LIKE` đã escape.
- [ ] Response không lộ mật khẩu, token hay PII của user khác. Lỗi 500 không lộ message gốc.
- [ ] Log không chứa token, mật khẩu hay PII.
- [ ] Không có secret hard-code. Không đụng tới `keys/*.pem`.
- [ ] Endpoint nhạy cảm có rate limit. Webhook có verify chữ ký. `/internal/**` có xác thực.
- [ ] Nếu đổi logic JWT: đã đồng bộ ở cả product, order và notice.

### C. Xử lý lỗi (`rules/error-handling.md`)
- [ ] Lỗi nghiệp vụ ném exception của service, kèm mã lỗi trong enum và `HttpStatus` đúng.
- [ ] Message key có mặt ở **cả** `messages_vi` và `messages_en` (auth/product).
- [ ] Không try/catch nuốt lỗi. Không có `return null` hay body `success=false`.
- [ ] Exception mới của thư viện đã được map trong `GlobalExceptionHandler`.

### D. Persistence (`rules/persistence.md`)
- [ ] Entity: `tb_*`, `snake_case`, `EnumType.STRING`, kế thừa `BaseEntity`, không dùng `@Data`.
- [ ] `@Transactional` đặt ở service (`readOnly` cho đọc).
- [ ] Không có N+1 hay query trong vòng lặp.
- [ ] Cập nhật số lượng/tiền có chống race. Chuyển trạng thái có kiểm tra trạng thái hiện tại.
- [ ] Cột mới nullable hoặc có default. Thay đổi schema phá vỡ thì đã báo user.

### E. Kafka (`rules/kafka-events.md`), nếu có
- [ ] Tên topic khớp ở mọi service. Key là ID aggregate.
- [ ] Event gửi sau commit. Consumer idempotent.
- [ ] Mọi bản copy DTO event đã cập nhật.

### F. Quy ước & build (`rules/code-conventions.md`)
- [ ] Đúng phân lớp và package của service. Đặt tên đúng quy ước. Dùng constructor injection.
- [ ] Comment và log bằng tiếng Việt, log dùng tham số `{}`.
- [ ] `./gradlew build -x test` pass trong service bị sửa (chạy thật, ghi kết quả).

## Đầu ra

1. Bảng tóm tắt theo nhóm A–F (số mục đạt / không đạt).
2. Danh sách ❌, xếp theo mức độ: **Bảo mật > Đúng đắn > Contract > Quy ước**.
3. Hỏi user có muốn sửa không. Chỉ tự sửa khi skill được gọi từ `new-api`, hoặc khi user đã đồng ý.
