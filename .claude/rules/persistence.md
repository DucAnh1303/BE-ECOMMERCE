---
paths:
  - "**/domain/**"
  - "**/infrastructure/**"
  - "**/application/**"
  - "**/messaging/**"
  - "**/resources/sql/**"
---

# Tiêu chuẩn persistence (JPA)

## Entity

- Đặt tên bảng `tb_<snake_case>` qua `@Entity(name = ...)` hoặc `@Table(name = ...)`, và tên cột `snake_case` qua `@Column(name = ...)`.
- Kế thừa `BaseEntity` của service để có `create_time`/`update_time`.
- Khoá chính: `@Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;`.
- Enum: `@Enumerated(EnumType.STRING)` + `@JdbcTypeCode(SqlTypes.VARCHAR)`. **Không** dùng `ORDINAL`. Thiếu `@JdbcTypeCode` thì Hibernate tạo cột `ENUM(...)` trên MySQL, thêm giá trị enum mới sẽ lỗi khi ghi.
- Tiền: `Long`/`long`. Không dùng `double`.
- Ràng buộc:
  - Khai báo `nullable`, `length` và `unique` trên `@Column`.
  - Unique nhiều cột thì khai báo `@Table(uniqueConstraints = ...)`.
  - Cột hay được lọc thì thêm `@Index`.
- Quan hệ:
  - Mặc định `fetch = FetchType.LAZY` (với `@ManyToOne` phải ghi rõ).
  - Tham chiếu sang **service khác** chỉ lưu ID (`userId`, `productId`). Không có quan hệ JPA xuyên service.
- Cột mới trên bảng đã có dữ liệu phải nullable, hoặc có default. Với dữ liệu cũ (`null`), xử lý qua getter "effective", giống `UserEntity.getEffectiveStatus()`.

## Schema

- Schema do `ddl-auto: update` quản lý, không có migration. Hệ quả:
  - Đổi tên hoặc xoá cột **không** tự xảy ra. Cần báo user và đưa ra câu SQL thủ công.
  - Không đổi kiểu cột đã có dữ liệu nếu chưa hỏi user.
- Dữ liệu mẫu của product: `resources/sql/data.sql`.

## Repository & truy vấn

- Ưu tiên derived query của Spring Data. Truy vấn phức tạp thì dùng `@Query` JPQL với `:param`. Chỉ dùng native SQL khi bắt buộc, và luôn truyền tham số.
- Danh sách phải nhận `Pageable` và trả `Page<T>`, để lấy được `getTotalElements()`.
- Tránh N+1: dùng `@EntityGraph` hoặc `JOIN FETCH` khi cần quan hệ. Không gọi repository trong vòng lặp.
- Lấy theo ID kèm kiểm tra chủ sở hữu thì dùng `findByIdAndUserId(id, userId)`. Đừng `findById` rồi quên kiểm tra.

## Transaction

- Đặt `@Transactional` ở **service**, không đặt ở controller hay repository.
  - Method đọc: `@Transactional(readOnly = true)`.
  - Method ghi nhiều bảng hoặc đọc-rồi-ghi: `@Transactional`.
- Không gọi Feign/HTTP bên ngoài bên trong transaction ghi DB nếu tránh được.
- Gửi Kafka event phụ thuộc kết quả commit thì gửi **sau commit**: dùng `TransactionSynchronization.afterCommit` hoặc `@TransactionalEventListener(phase = AFTER_COMMIT)`, như `VendorApprovalEventPublisher`.
- Cập nhật tồn kho hay số dư phải chống race condition. Product dùng khoá bi quan: `ProductRepository.findAllByIdInForUpdate` (`@Lock(PESSIMISTIC_WRITE)`, **sắp theo id** để tránh deadlock) rồi kiểm tra và trừ trong cùng transaction. Cách khác: `@Version`, hoặc `UPDATE ... SET stock = stock - :q WHERE id = :id AND stock >= :q` rồi kiểm tra số dòng bị ảnh hưởng.
- Chuyển trạng thái do nhiều nguồn cùng tác động (consumer Kafka, job, API) thì khoá dòng trước: `findByIdForUpdate`.
- Job quét định kỳ chạy được nhiều instance: khoá lô bằng `SKIP LOCKED` (`@QueryHints(jakarta.persistence.lock.timeout = -2)` + `PESSIMISTIC_WRITE`), như `OutboxEventRepository.lockBatch`.
- Thời hạn (TTL) nghiệp vụ lưu bằng cột thời điểm (`reservedUntil`, `expiresAt`) + job quét, không dựa vào Redis key-expiry.
- Chuyển trạng thái (state machine) phải kiểm tra trạng thái hiện tại trước khi đổi. Sai trạng thái thì ném lỗi 409.
