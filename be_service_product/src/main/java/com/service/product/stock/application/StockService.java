package com.service.product.stock.application;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.service.product.config.SagaProperties;
import com.service.product.messaging.event.OrderCreatedEvent;
import com.service.product.messaging.event.OrderOutcomeEvent;
import com.service.product.messaging.event.StockFailedEvent;
import com.service.product.messaging.event.StockReleasedEvent;
import com.service.product.messaging.event.StockReservedEvent;
import com.service.product.messaging.SagaTopics;
import com.service.product.messaging.idempotency.ProcessedEventService;
import com.service.product.messaging.outbox.OutboxService;
import com.service.product.stock.api.request.CheckStockRequest;
import com.service.product.stock.api.response.CheckStockResponse;
import com.service.product.product.domain.ProductEntity;
import com.service.product.stock.domain.StockReservationEntity;
import com.service.product.stock.domain.StockReservationStatus;
import com.service.product.product.infrastructure.ProductRepository;
import com.service.product.stock.infrastructure.StockReservationRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Giữ / hoàn / chốt tồn kho trong saga đặt hàng.
 *
 * <p>Chống trừ kho 2 lần và race condition bằng ba lớp:</p>
 * <ol>
 *   <li>{@code tb_processed_event}: cùng một event (eventId) chỉ xử lý một lần.</li>
 *   <li>{@code tb_stock_reservation} unique theo orderId: mỗi đơn chỉ trừ kho một lần,
 *       hoàn kho chỉ khi đang RESERVED.</li>
 *   <li>Khoá {@code SELECT ... FOR UPDATE} các sản phẩm theo thứ tự id trước khi kiểm tra
 *       và trừ kho, nên hai đơn đồng thời không bán vượt tồn kho.</li>
 * </ol>
 * Event phát ra đi qua outbox, commit cùng transaction với thay đổi kho.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StockService {

    public static final String REASON_OUT_OF_STOCK = "OUT_OF_STOCK";
    public static final String REASON_PRODUCT_NOT_FOUND = "PRODUCT_NOT_FOUND";
    public static final String REASON_PRICE_CHANGED = "PRICE_CHANGED";
    public static final String REASON_INVALID_ORDER = "INVALID_ORDER";
    public static final String REASON_RESERVATION_EXPIRED = "RESERVATION_EXPIRED";

    private static final TypeReference<List<ReservedItem>> ITEMS_TYPE = new TypeReference<>() { };

    private final ProductRepository productRepository;
    private final StockReservationRepository reservationRepository;
    private final OutboxService outboxService;
    private final ProcessedEventService processedEventService;
    private final SagaProperties sagaProperties;
    private final ObjectMapper objectMapper;

    /** Một dòng hàng đã trừ kho, lưu trong {@code StockReservationEntity.items}. */
    public record ReservedItem(Long productId, Integer quantity) {
    }

    // ═══════════════════════════════════════════════════════════════════════
    // order.created → giữ hàng
    // ═══════════════════════════════════════════════════════════════════════
    @Transactional
    public void reserveStock(OrderCreatedEvent event) {
        if (!processedEventService.markIfNew(event.getEventId(), SagaTopics.ORDER_CREATED)) {
            return;
        }
        Long orderId = event.getOrderId();
        var existing = reservationRepository.findByOrderId(orderId);
        if (existing.isPresent()) {
            log.info("[Stock] orderId={} đã có reservation {}, bỏ qua order.created",
                    orderId, existing.get().getStatus());
            return;
        }

        List<OrderCreatedEvent.OrderItemEvent> items = event.getItems();
        if (items == null || items.isEmpty() || items.stream().anyMatch(this::isInvalidItem)) {
            fail(event, REASON_INVALID_ORDER, Map.of());
            return;
        }

        // Gộp số lượng theo sản phẩm (đơn có thể chứa trùng productId), sắp theo id
        Map<Long, Integer> requested = items.stream().collect(Collectors.toMap(
                OrderCreatedEvent.OrderItemEvent::getProductId,
                OrderCreatedEvent.OrderItemEvent::getQuantity,
                Integer::sum, TreeMap::new));

        Map<Long, ProductEntity> products = productRepository.findAllByIdInForUpdate(requested.keySet()).stream()
                .collect(Collectors.toMap(ProductEntity::getId, Function.identity()));

        // Kiểm tra toàn bộ trước, chưa trừ gì
        for (OrderCreatedEvent.OrderItemEvent item : items) {
            ProductEntity product = products.get(item.getProductId());
            if (product == null) {
                fail(event, REASON_PRODUCT_NOT_FOUND, Map.of("productId", item.getProductId()));
                return;
            }
            if (product.getProPrice() != item.getUnitPrice()) {
                fail(event, REASON_PRICE_CHANGED, Map.of(
                        "productId", product.getId(),
                        "expectedPrice", item.getUnitPrice(),
                        "currentPrice", product.getProPrice()));
                return;
            }
        }
        for (Map.Entry<Long, Integer> entry : requested.entrySet()) {
            ProductEntity product = products.get(entry.getKey());
            if (product.getProStock() < entry.getValue()) {
                fail(event, REASON_OUT_OF_STOCK, Map.of(
                        "productId", product.getId(),
                        "requested", entry.getValue(),
                        "available", product.getProStock()));
                return;
            }
        }

        List<ReservedItem> reserved = new ArrayList<>();
        requested.forEach((productId, quantity) -> {
            ProductEntity product = products.get(productId);
            product.setProStock(product.getProStock() - quantity);
            reserved.add(new ReservedItem(productId, quantity));
        });

        Instant expiresAt = Instant.now()
                .plus(sagaProperties.getReservationTtl())
                .plus(sagaProperties.getReleaseGrace());
        reservationRepository.save(StockReservationEntity.builder()
                .orderId(orderId)
                .userId(event.getUserId())
                .status(StockReservationStatus.RESERVED)
                .items(toJson(reserved))
                .expiresAt(expiresAt)
                .build());

        outboxService.enqueue(SagaTopics.STOCK_RESERVED, orderId, StockReservedEvent.builder()
                .orderId(orderId)
                .userId(event.getUserId())
                .totalAmount(event.getTotalAmount())
                .build());
        log.info("[Stock] Giữ hàng thành công orderId={} items={} hết hạn {}", orderId, reserved, expiresAt);
    }

    private boolean isInvalidItem(OrderCreatedEvent.OrderItemEvent item) {
        return item.getProductId() == null || item.getQuantity() == null || item.getQuantity() <= 0
                || item.getUnitPrice() == null;
    }

    private void fail(OrderCreatedEvent event, String reasonCode, Map<String, Object> params) {
        reservationRepository.save(StockReservationEntity.builder()
                .orderId(event.getOrderId())
                .userId(event.getUserId())
                .status(StockReservationStatus.FAILED)
                .reasonCode(reasonCode)
                .build());
        outboxService.enqueue(SagaTopics.STOCK_FAILED, event.getOrderId(), StockFailedEvent.builder()
                .orderId(event.getOrderId())
                .userId(event.getUserId())
                .reasonCode(reasonCode)
                .reasonParams(new LinkedHashMap<>(params))
                .build());
        log.warn("[Stock] Giữ hàng thất bại orderId={} reason={} params={}", event.getOrderId(), reasonCode, params);
    }

    // ═══════════════════════════════════════════════════════════════════════
    // order.payment.failed / order.cancelled / order.expired → hoàn kho
    // ═══════════════════════════════════════════════════════════════════════
    @Transactional
    public void releaseStock(OrderOutcomeEvent event, String topic) {
        if (!processedEventService.markIfNew(event.getEventId(), topic)) {
            return;
        }
        Long orderId = event.getOrderId();
        var found = reservationRepository.findByOrderIdForUpdate(orderId);
        if (found.isEmpty()) {
            // Huỷ/hết hạn đến trước order.created: ghi REJECTED để order.created đến sau không trừ kho
            reservationRepository.save(StockReservationEntity.builder()
                    .orderId(orderId)
                    .userId(event.getUserId())
                    .status(StockReservationStatus.REJECTED)
                    .reasonCode(event.getReasonCode())
                    .build());
            log.warn("[Stock] {} đến trước order.created cho orderId={}, ghi REJECTED", topic, orderId);
            return;
        }

        StockReservationEntity reservation = found.get();
        switch (reservation.getStatus()) {
            case RESERVED -> {
                restore(reservation);
                reservation.setStatus(StockReservationStatus.RELEASED);
                reservation.setReasonCode(event.getReasonCode());
                reservation.setReleasedAt(Instant.now());
                log.info("[Stock] Hoàn kho orderId={} do {} ({})", orderId, topic, event.getReasonCode());
            }
            case CONFIRMED -> log.error("[Stock] SAI LỆCH: orderId={} đã CONFIRMED nhưng nhận {}, không hoàn kho",
                    orderId, topic);
            default -> log.info("[Stock] orderId={} đang {}, bỏ qua {}", orderId, reservation.getStatus(), topic);
        }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // order.payment.success → chốt reservation (sweeper không thu hồi nữa)
    // ═══════════════════════════════════════════════════════════════════════
    @Transactional
    public void confirmStock(OrderOutcomeEvent event) {
        if (!processedEventService.markIfNew(event.getEventId(), SagaTopics.PAYMENT_SUCCESS)) {
            return;
        }
        var found = reservationRepository.findByOrderIdForUpdate(event.getOrderId());
        if (found.isEmpty()) {
            log.error("[Stock] SAI LỆCH: orderId={} thanh toán thành công nhưng không có reservation", event.getOrderId());
            return;
        }
        StockReservationEntity reservation = found.get();
        if (reservation.getStatus() == StockReservationStatus.RESERVED) {
            reservation.setStatus(StockReservationStatus.CONFIRMED);
            reservation.setExpiresAt(null);
            log.info("[Stock] Chốt reservation orderId={}", event.getOrderId());
        } else if (reservation.getStatus() != StockReservationStatus.CONFIRMED) {
            log.error("[Stock] SAI LỆCH: orderId={} thanh toán thành công nhưng reservation đang {}",
                    event.getOrderId(), reservation.getStatus());
        }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // Sweeper: tự thu hồi reservation quá hạn (lưới an toàn khi order không gửi expired)
    // ═══════════════════════════════════════════════════════════════════════
    @Transactional
    public int releaseExpiredReservations() {
        List<StockReservationEntity> expired = reservationRepository.lockExpired(
                StockReservationStatus.RESERVED, Instant.now(),
                PageRequest.of(0, sagaProperties.getSweepBatchSize()));
        for (StockReservationEntity reservation : expired) {
            restore(reservation);
            reservation.setStatus(StockReservationStatus.EXPIRED);
            reservation.setReasonCode(REASON_RESERVATION_EXPIRED);
            reservation.setReleasedAt(Instant.now());
            outboxService.enqueue(SagaTopics.STOCK_RELEASED, reservation.getOrderId(), StockReleasedEvent.builder()
                    .orderId(reservation.getOrderId())
                    .userId(reservation.getUserId())
                    .reasonCode(REASON_RESERVATION_EXPIRED)
                    .build());
            log.warn("[Stock] Reservation orderId={} quá hạn, đã tự hoàn kho", reservation.getOrderId());
        }
        return expired.size();
    }

    private void restore(StockReservationEntity reservation) {
        List<ReservedItem> items = fromJson(reservation.getItems());
        Map<Long, Integer> quantities = items.stream().collect(Collectors.toMap(
                ReservedItem::productId, ReservedItem::quantity, Integer::sum, TreeMap::new));
        Map<Long, ProductEntity> products = productRepository.findAllByIdInForUpdate(quantities.keySet()).stream()
                .collect(Collectors.toMap(ProductEntity::getId, Function.identity()));
        quantities.forEach((productId, quantity) -> {
            ProductEntity product = products.get(productId);
            if (product == null) {
                log.warn("[Stock] Sản phẩm productId={} đã bị xoá, bỏ qua hoàn {} cái (orderId={})",
                        productId, quantity, reservation.getOrderId());
                return;
            }
            product.setProStock(product.getProStock() + quantity);
        });
    }

    // ═══════════════════════════════════════════════════════════════════════
    // REST: kiểm tra nhanh tồn kho (chỉ đọc)
    // ═══════════════════════════════════════════════════════════════════════
    @Transactional(readOnly = true)
    public CheckStockResponse checkStockApi(CheckStockRequest request) {
        List<Long> ids = request.getItems().stream().map(CheckStockRequest.Item::getProductId).toList();
        Map<Long, ProductEntity> products = productRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(ProductEntity::getId, Function.identity()));

        List<CheckStockResponse.ItemAvailability> list = new ArrayList<>();
        boolean allAvailable = true;
        for (CheckStockRequest.Item item : request.getItems()) {
            ProductEntity product = products.get(item.getProductId());
            boolean available = product != null && product.getProStock() >= item.getQuantity();
            allAvailable &= available;
            list.add(CheckStockResponse.ItemAvailability.builder()
                    .productId(item.getProductId())
                    .productName(product != null ? product.getProName() : null)
                    .requestedQuantity(item.getQuantity())
                    .currentStock(product != null ? product.getProStock() : 0)
                    .currentPrice(product != null ? product.getProPrice() : null)
                    .isAvailable(available)
                    .reasonCode(product == null ? REASON_PRODUCT_NOT_FOUND : available ? null : REASON_OUT_OF_STOCK)
                    .build());
        }
        return CheckStockResponse.builder().allAvailable(allAvailable).items(list).build();
    }

    private String toJson(List<ReservedItem> items) {
        try {
            return objectMapper.writeValueAsString(items);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Không serialize được danh sách giữ hàng", e);
        }
    }

    private List<ReservedItem> fromJson(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, ITEMS_TYPE);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Không đọc được danh sách giữ hàng", e);
        }
    }
}
