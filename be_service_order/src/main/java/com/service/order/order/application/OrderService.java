package com.service.order.order.application;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.service.order.common.paging.PageQuery;
import com.service.order.common.paging.PageResponse;
import com.service.order.common.web.Caller;
import com.service.order.config.SagaProperties;
import com.service.order.order.api.request.OrderCreateRequest;
import com.service.order.order.api.response.OrderResponse;
import com.service.order.order.api.request.PaymentConfirmRequest;
import com.service.order.order.api.request.PaymentRequest;
import com.service.order.order.domain.OrderEntity;
import com.service.order.order.domain.OrderItemEntity;
import com.service.order.order.domain.OrderStatus;
import com.service.order.messaging.event.OrderCancelledEvent;
import com.service.order.messaging.event.OrderCreatedEvent;
import com.service.order.messaging.event.OrderExpiredEvent;
import com.service.order.messaging.event.PaymentFailedEvent;
import com.service.order.messaging.event.PaymentSuccessEvent;
import com.service.order.messaging.event.StockFailedEvent;
import com.service.order.messaging.event.StockReleasedEvent;
import com.service.order.messaging.event.StockReservedEvent;
import com.service.order.common.error.ErrorCode;
import com.service.order.common.error.BusinessException;
import com.service.order.order.infrastructure.kafka.OrderEventProducer;
import com.service.order.messaging.SagaTopics;
import com.service.order.messaging.idempotency.ProcessedEventService;
import com.service.order.order.infrastructure.OrderRepository;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Điều phối saga đặt hàng phía order (choreography qua Kafka, xem {@link SagaTopics}).
 *
 * <ul>
 *   <li>Mọi event phát ra đi qua outbox, commit cùng transaction với đơn hàng.</li>
 *   <li>Mọi event nhận vào được khử trùng theo {@code eventId} ({@link ProcessedEventService})
 *       và chỉ chuyển trạng thái hợp lệ theo {@link OrderStatus}.</li>
 *   <li>Đơn được khoá {@code SELECT ... FOR UPDATE} khi chuyển trạng thái, để consumer,
 *       job hết hạn và API của user không ghi đè lẫn nhau.</li>
 *   <li>Giữ hàng có hạn: quá {@code reservedUntil} mà chưa thanh toán thì đơn EXPIRED
 *       và product hoàn kho ({@link OrderExpiryJob}).</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderEventProducer eventProducer;
    private final ProcessedEventService processedEventService;
    private final SagaProperties sagaProperties;
    private final ObjectMapper objectMapper;

    /** Field sort cho phép ở API danh sách đơn → thuộc tính entity */
    private static final Map<String, String> ORDER_SORT_FIELDS = Map.of(
            "createTime", "createTime",
            "totalAmount", "totalAmount");

    // ═══════════════════════════════════════════════════════════════════════
    // [STEP 1] Tạo đơn → PENDING + order.created
    // ═══════════════════════════════════════════════════════════════════════
    @RateLimiter(name = "orderCreate")
    @Transactional
    public OrderResponse createOrder(Caller caller, OrderCreateRequest request) {
        if (caller.hasRole("SELLER_VENDOR")) {
            throw new BusinessException(ErrorCode.ORDER_SELLER_NOT_ALLOWED, "userId=" + caller.userId());
        }
        Long userId = caller.userId();
        String userName = caller.userName();
        long totalAmount = request.getItems().stream()
                .mapToLong(item -> item.getUnitPrice() * item.getQuantity())
                .sum();

        OrderEntity order = OrderEntity.builder()
                .userId(userId)
                .userName(userName)
                .totalAmount(totalAmount)
                .shippingAddress(request.getShippingAddress())
                .note(request.getNote())
                .status(OrderStatus.PENDING)
                .build();

        List<OrderItemEntity> items = request.getItems().stream()
                .map(item -> OrderItemEntity.builder()
                        .order(order)
                        .productId(item.getProductId())
                        .productName(item.getProductName())
                        .quantity(item.getQuantity())
                        .unitPrice(item.getUnitPrice())
                        .subtotal(item.getUnitPrice() * item.getQuantity())
                        .build())
                .toList();
        order.getItems().addAll(items);

        OrderEntity saved = orderRepository.save(order);

        eventProducer.publishOrderCreated(OrderCreatedEvent.builder()
                .orderId(saved.getId())
                .userId(userId)
                .userName(userName)
                .totalAmount(totalAmount)
                .items(saved.getItems().stream()
                        .map(item -> OrderCreatedEvent.OrderItemEvent.builder()
                                .productId(item.getProductId())
                                .productName(item.getProductName())
                                .quantity(item.getQuantity())
                                .unitPrice(item.getUnitPrice())
                                .build())
                        .toList())
                .build());

        log.info("[Saga][STEP-1] Tạo orderId={} userId={} → PENDING, đã ghi order.created vào outbox", saved.getId(), userId);
        return OrderResponse.from(saved);
    }

    // ═══════════════════════════════════════════════════════════════════════
    // [STEP 2] Kết quả giữ hàng từ product
    // ═══════════════════════════════════════════════════════════════════════
    @Transactional
    public void handleStockReserved(StockReservedEvent event) {
        if (!processedEventService.markIfNew(event.getEventId(), SagaTopics.STOCK_RESERVED)) {
            return;
        }
        OrderEntity order = lockOrderOrThrow(event.getOrderId());
        if (order.getStatus() != OrderStatus.PENDING) {
            // Đơn đã huỷ/hết hạn trước đó: order.cancelled / order.expired đã được gửi,
            // product sẽ hoàn kho theo reservation nên không cần bù thêm.
            log.info("[Saga][STEP-2a] orderId={} đang {}, bỏ qua stock.reserved", order.getId(), order.getStatus());
            return;
        }
        Instant reservedUntil = Instant.now().plus(sagaProperties.getReservationTtl());
        order.setStatus(OrderStatus.STOCK_RESERVED);
        order.setReservedUntil(reservedUntil);
        log.info("[Saga][STEP-2a] orderId={} → STOCK_RESERVED, giữ hàng đến {}", order.getId(), reservedUntil);
    }

    @Transactional
    public void handleStockFailed(StockFailedEvent event) {
        if (!processedEventService.markIfNew(event.getEventId(), SagaTopics.STOCK_FAILED)) {
            return;
        }
        OrderEntity order = lockOrderOrThrow(event.getOrderId());
        if (order.getStatus() != OrderStatus.PENDING) {
            log.info("[Saga][STEP-2b] orderId={} đang {}, bỏ qua stock.failed", order.getId(), order.getStatus());
            return;
        }
        order.setStatus(OrderStatus.STOCK_FAILED);
        order.setFailReason(event.getReasonCode());
        order.setFailParams(toJson(event.getReasonParams()));
        log.warn("[Saga][STEP-2b] orderId={} → STOCK_FAILED, reason={}", order.getId(), event.getReasonCode());
    }

    /**
     * Product tự thu hồi hàng do quá hạn (lưới an toàn khi order lỡ mất bước hết hạn).
     */
    @Transactional
    public void handleStockReleased(StockReleasedEvent event) {
        if (!processedEventService.markIfNew(event.getEventId(), SagaTopics.STOCK_RELEASED)) {
            return;
        }
        OrderEntity order = lockOrderOrThrow(event.getOrderId());
        OrderStatus status = order.getStatus();
        if (status == OrderStatus.PENDING || status.isHoldingStock()) {
            order.setStatus(OrderStatus.EXPIRED);
            order.setFailReason(event.getReasonCode());
            log.warn("[Saga][Release] orderId={} {} → EXPIRED do product thu hồi hàng ({})",
                    order.getId(), status, event.getReasonCode());
        } else if (status == OrderStatus.COMPLETED) {
            // Đã thanh toán nhưng product lại thu hồi hàng: sai lệch, cần đối soát tay
            log.error("[Saga][Release] SAI LỆCH: orderId={} đã COMPLETED nhưng product báo thu hồi hàng ({})",
                    order.getId(), event.getReasonCode());
        } else {
            log.info("[Saga][Release] orderId={} đang {}, bỏ qua stock.released", order.getId(), status);
        }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // [STEP 3] User thanh toán
    // ═══════════════════════════════════════════════════════════════════════
    @Transactional
    public OrderResponse payOrder(Long orderId, Long userId, PaymentRequest request) {
        OrderEntity order = lockOrderOrThrow(orderId);
        assertOwner(order, userId);

        switch (order.getStatus()) {
            case COMPLETED -> {
                return OrderResponse.from(order);
            }
            case PAYMENT_PENDING -> {
                OrderResponse response = OrderResponse.from(order);
                attachMockPaymentInfo(response, order);
                return response;
            }
            case EXPIRED -> throw new BusinessException(ErrorCode.ORDER_EXPIRED);
            case PENDING -> throw new BusinessException(ErrorCode.ORDER_RESERVATION_PENDING, "orderId=" + orderId);
            case STOCK_RESERVED -> {
                // tiếp tục bên dưới
            }
            default -> throw BusinessException.withArgs(ErrorCode.ORDER_INVALID_STATUS, order.getStatus().name());
        }

        if (isReservationOverdue(order)) {
            // Job hết hạn sẽ chuyển EXPIRED và hoàn kho; không cho bắt đầu thanh toán nữa
            throw new BusinessException(ErrorCode.ORDER_EXPIRED);
        }

        String method = request.getPaymentMethod() != null ? request.getPaymentMethod().toUpperCase() : "COD";
        log.info("[Payment] orderId={} bắt đầu thanh toán, phương thức={}", orderId, method);

        if ("COD".equals(method)) {
            order.setPaymentMethod("COD");
            order.setPaidAmount(0L);
            markCompleted(order);
            return OrderResponse.from(order);
        }

        String transactionId = "TXN-" + method + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        order.setPaymentMethod(method);
        order.setTransactionId(transactionId);

        if (Boolean.TRUE.equals(request.getMockAutoConfirm())) {
            order.setPaidAmount(order.getTotalAmount());
            order.setPaidAt(LocalDateTime.now());
            markCompleted(order);
            return OrderResponse.from(order);
        }

        order.setStatus(OrderStatus.PAYMENT_PENDING);
        log.info("[Payment] orderId={} → PAYMENT_PENDING (txnId={}), giữ hàng đến {}",
                orderId, transactionId, order.getReservedUntil());
        OrderResponse response = OrderResponse.from(order);
        attachMockPaymentInfo(response, order);
        return response;
    }

    // ═══════════════════════════════════════════════════════════════════════
    // [STEP 4] Cổng thanh toán / admin xác nhận
    // ═══════════════════════════════════════════════════════════════════════
    @Transactional(noRollbackFor = BusinessException.class)
    public OrderResponse confirmPayment(Long orderId, PaymentConfirmRequest request) {
        OrderEntity order = lockOrderOrThrow(orderId);
        boolean success = Boolean.TRUE.equals(request.getSuccess());

        if (order.getStatus() == OrderStatus.EXPIRED || order.getStatus() == OrderStatus.CANCELLED) {
            if (success) {
                // Tiền đã bị trừ nhưng hàng đã hoàn kho: không mở lại đơn, đánh dấu cần hoàn tiền
                order.setRefundRequired(Boolean.TRUE);
                log.warn("[Saga][Confirm] orderId={} đã {} nhưng cổng thanh toán báo thành công → cần hoàn tiền",
                        orderId, order.getStatus());
            }
            throw order.getStatus() == OrderStatus.EXPIRED
                    ? new BusinessException(ErrorCode.ORDER_EXPIRED)
                    : BusinessException.withArgs(ErrorCode.ORDER_INVALID_STATUS, order.getStatus().name());
        }
        // Thanh toán về muộn nhưng job hết hạn chưa chạy: hàng vẫn còn giữ (product có thời gian grace) nên vẫn chấp nhận
        if (!order.getStatus().isHoldingStock()) {
            throw BusinessException.withArgs(ErrorCode.ORDER_INVALID_STATUS, order.getStatus().name());
        }

        if (success) {
            if (request.getTransactionId() != null) {
                order.setTransactionId(request.getTransactionId());
            }
            if (request.getPaymentMethod() != null) {
                order.setPaymentMethod(request.getPaymentMethod());
            }
            order.setPaidAmount(request.getPaidAmount() != null ? request.getPaidAmount() : order.getTotalAmount());
            order.setPaidAt(LocalDateTime.now());
            order.setFailReason(null);
            markCompleted(order);
            return OrderResponse.from(order);
        }

        order.setStatus(OrderStatus.PAYMENT_FAILED);
        order.setFailReason(OrderFailReason.PAYMENT_DECLINED);
        eventProducer.publishPaymentFailed(PaymentFailedEvent.builder()
                .orderId(order.getId())
                .userId(order.getUserId())
                .reasonCode(OrderFailReason.PAYMENT_DECLINED)
                .build());
        log.warn("[Saga][Confirm] orderId={} → PAYMENT_FAILED, product sẽ hoàn kho", orderId);
        return OrderResponse.from(order);
    }

    // ═══════════════════════════════════════════════════════════════════════
    // [STEP 5] User huỷ đơn
    // ═══════════════════════════════════════════════════════════════════════
    @Transactional
    public OrderResponse cancelOrder(Long orderId, Long userId) {
        OrderEntity order = lockOrderOrThrow(orderId);
        assertOwner(order, userId);
        if (order.getStatus() == OrderStatus.COMPLETED) {
            throw new BusinessException(ErrorCode.ORDER_ALREADY_COMPLETED);
        }
        if (order.getStatus().isFinal()) {
            // Huỷ lặp lại hoặc đơn đã kết thúc: trả trạng thái hiện tại (idempotent)
            return OrderResponse.from(order);
        }

        OrderStatus previous = order.getStatus();
        order.setStatus(OrderStatus.CANCELLED);
        order.setFailReason(OrderFailReason.CANCELLED_BY_USER);
        // Kể cả khi PENDING: product chưa giữ hàng thì ghi REJECTED để order.created đến sau bị từ chối
        eventProducer.publishOrderCancelled(OrderCancelledEvent.builder()
                .orderId(order.getId())
                .userId(order.getUserId())
                .reasonCode(OrderFailReason.CANCELLED_BY_USER)
                .build());
        log.warn("[Saga][Cancel] orderId={} {} → CANCELLED, đã ghi order.cancelled", orderId, previous);
        return OrderResponse.from(order);
    }

    // ═══════════════════════════════════════════════════════════════════════
    // [TTL] Hết hạn giữ hàng / chờ quá lâu — gọi từ OrderExpiryJob
    // ═══════════════════════════════════════════════════════════════════════
    @Transactional
    public int expireOverdueOrders() {
        PageRequest batch = PageRequest.of(0, sagaProperties.getSweepBatchSize());
        Instant now = Instant.now();
        int count = 0;

        for (OrderEntity order : orderRepository.lockReservationExpired(
                List.of(OrderStatus.STOCK_RESERVED, OrderStatus.PAYMENT_PENDING), now, batch)) {
            expire(order, OrderFailReason.RESERVATION_EXPIRED);
            count++;
        }

        LocalDateTime pendingBefore = LocalDateTime.now().minus(sagaProperties.getPendingTimeout());
        for (OrderEntity order : orderRepository.lockStalePending(OrderStatus.PENDING, pendingBefore, batch)) {
            expire(order, OrderFailReason.STOCK_TIMEOUT);
            count++;
        }
        return count;
    }

    private void expire(OrderEntity order, String reasonCode) {
        OrderStatus previous = order.getStatus();
        order.setStatus(OrderStatus.EXPIRED);
        order.setFailReason(reasonCode);
        eventProducer.publishOrderExpired(OrderExpiredEvent.builder()
                .orderId(order.getId())
                .userId(order.getUserId())
                .reasonCode(reasonCode)
                .build());
        log.warn("[Saga][Expire] orderId={} {} → EXPIRED ({}), product sẽ hoàn kho", order.getId(), previous, reasonCode);
    }

    // ═══════════════════════════════════════════════════════════════════════
    // Query
    // ═══════════════════════════════════════════════════════════════════════
    /** Chủ đơn hoặc ADMIN; đơn của người khác trả 404 để không lộ là đơn tồn tại. */
    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Caller caller, Long orderId) {
        OrderEntity order = (caller.isAdmin()
                ? orderRepository.findById(orderId)
                : orderRepository.findByIdAndUserId(orderId, caller.userId()))
                .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND, "orderId=" + orderId));
        return toResponse(order);
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> getMyOrders(Long userId, PageQuery query) {
        Pageable pageable = query.toPageable(ORDER_SORT_FIELDS, Sort.by(Sort.Direction.DESC, "createTime"));
        return PageResponse.from(orderRepository.findByUserId(userId, pageable), this::toResponse);
    }

    private OrderResponse toResponse(OrderEntity order) {
        OrderResponse response = OrderResponse.from(order);
        if (order.getStatus() == OrderStatus.PAYMENT_PENDING) {
            attachMockPaymentInfo(response, order);
        }
        return response;
    }

    private void assertOwner(OrderEntity order, Long userId) {
        if (!Objects.equals(order.getUserId(), userId)) {
            throw new BusinessException(ErrorCode.ORDER_NOT_FOUND,
                    "userId=" + userId + " truy cập đơn không thuộc về mình orderId=" + order.getId());
        }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // Helpers
    // ═══════════════════════════════════════════════════════════════════════
    private OrderEntity lockOrderOrThrow(Long orderId) {
        return orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND, "orderId=" + orderId));
    }

    private boolean isReservationOverdue(OrderEntity order) {
        return order.getReservedUntil() != null && Instant.now().isAfter(order.getReservedUntil());
    }

    private void markCompleted(OrderEntity order) {
        order.setStatus(OrderStatus.COMPLETED);
        eventProducer.publishPaymentSuccess(PaymentSuccessEvent.builder()
                .orderId(order.getId())
                .userId(order.getUserId())
                .totalAmount(order.getTotalAmount())
                .paidAmount(order.getPaidAmount())
                .paymentMethod(order.getPaymentMethod())
                .paidAt(Instant.now())
                .build());
        log.info("[Payment] orderId={} → COMPLETED ({}), đã ghi order.payment.success", order.getId(), order.getPaymentMethod());
    }

    private String toJson(Map<String, Object> params) {
        if (params == null || params.isEmpty()) {
            return null;
        }
        try {
            String json = objectMapper.writeValueAsString(params);
            return json.length() > 1000 ? null : json;
        } catch (JsonProcessingException e) {
            log.warn("[Saga] Không serialize được reasonParams: {}", e.getMessage());
            return null;
        }
    }

    private void attachMockPaymentInfo(OrderResponse response, OrderEntity order) {
        String txnId = order.getTransactionId() != null ? order.getTransactionId() : "TXN-TEST";
        response.setMockPaymentInfo(OrderResponse.MockPaymentInfo.builder()
                .paymentUrl("/api/v1/order/" + order.getId() + "/confirm-payment")
                .qrCodeData(String.format("00020101021238540010A0000007270124000697042201100001234567895303704540%d5802VN5911SHOPDA6007HA_NOI62200816%s6304",
                        order.getTotalAmount(), txnId))
                .deepLink("shopda://payment/" + txnId)
                .testInstruction("Mô phỏng thanh toán: POST /api/v1/order/" + order.getId()
                        + "/confirm-payment với body {\"transactionId\": \"" + txnId + "\", \"success\": true, \"paidAmount\": "
                        + order.getTotalAmount() + "} trước khi hết hạn giữ hàng.")
                .build());
    }
}
