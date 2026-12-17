---
paths:
  - "**/kafka/**"
  - "**/event/**"
  - "**/messaging/**"
  - "**/*Kafka*.java"
  - "**/*Listener.java"
---

# Tiêu chuẩn Kafka / event

## Topic

- Tên topic: `<domain>.<entity>.<event>` viết thường, phân tách bằng dấu chấm, ví dụ `order.stock.reserved`, `auth.vendor.approval`. Topic DLQ dùng hậu tố `.dlq`.
- Topic saga đặt hằng trong `messaging/SagaTopics` của từng service (order là nguồn chuẩn, product/notice giữ bản copy). Thêm hoặc đổi topic thì sửa **cả ba** bản và thêm vào `KafkaConfig.sagaTopics()` của order.
- Topic mới của service khác: khai báo trong `application.yaml` (`app.<feature>.topic`) rồi đọc qua properties.

## Message

- Key là ID của aggregate (`orderId`, `vendorId`) để giữ thứ tự theo từng aggregate.
- Value là JSON, **không có type header**. Bên consumer có bản copy DTO riêng, hoặc parse sang `Map`.
- Event là DTO bất biến, gồm:
  - `eventType` (nếu topic chứa nhiều loại event).
  - ID aggregate.
  - `userId` nếu notice cần đẩy cho user. Message không có `userId` sẽ bị notice bỏ qua.
  - `occurredAt` (`Instant`).
  - Payload tối thiểu.
- **Không** đặt PII nhạy cảm, token hay secret vào event.
- Đổi cấu trúc event:
  - Chỉ thêm field optional (tương thích ngược).
  - Cập nhật **mọi bản copy** ở phía producer lẫn consumer (order `event/`, product `kafka/event/`, notice listener, auth `event/`).
  - Consumer phải bỏ qua field lạ (`FAIL_ON_UNKNOWN_PROPERTIES=false`).

## Producer

- Event saga (order, product) **bắt buộc** đi qua transactional outbox: `outboxService.enqueue(topic, aggregateId, event)` bên trong transaction nghiệp vụ. Không gọi `kafkaTemplate.send` trực tiếp trong service.
- `eventId` (UUID) và `occurredAt` do outbox tự gắn; DTO event không cần khai báo ở phía producer.
- Service chưa có outbox (auth): gửi sau khi transaction DB commit (xem `persistence.md`).
- Lỗi Kafka trong luồng phụ (thông báo) thì chỉ log, không làm hỏng nghiệp vụ chính. Lỗi trong bước saga thì phải có cơ chế bù (compensation) hoặc retry.

## Consumer

- **Idempotent**: một message có thể đến nhiều lần.
  - Handler trong service gọi `processedEventService.markIfNew(eventId, topic)` **trong cùng transaction** với xử lý nghiệp vụ; trả `false` thì return.
  - Vẫn kiểm tra trạng thái hiện tại (state machine, reservation) cho event cũ chưa có `eventId` và trường hợp sai thứ tự giữa các topic.
- Consumer chỉ parse rồi gọi service; không try/catch nuốt lỗi.
- Order/product: manual ack (`MANUAL_IMMEDIATE`), retry 3 lần × 2s, rồi đẩy sang `order.dlq` / `product.dlq`. Consumer mới phải dùng cùng `ContainerFactory`.
- Không nuốt exception khi xử lý thất bại mà cần retry. Phải ném ra để error handler retry hoặc đẩy DLQ.
- Mỗi bước saga phải có bước bù tương ứng. Ví dụ: payment failed → hoàn kho.
