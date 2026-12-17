package com.service.order.order.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.service.order.common.error.BusinessException;
import com.service.order.common.error.ErrorCode;
import com.service.order.common.web.Caller;
import com.service.order.config.SagaProperties;
import com.service.order.messaging.event.OrderCancelledEvent;
import com.service.order.messaging.event.StockReservedEvent;
import com.service.order.messaging.idempotency.ProcessedEventService;
import com.service.order.order.api.request.OrderCreateRequest;
import com.service.order.order.api.request.PaymentRequest;
import com.service.order.order.domain.OrderEntity;
import com.service.order.order.domain.OrderStatus;
import com.service.order.order.infrastructure.OrderRepository;
import com.service.order.order.infrastructure.kafka.OrderEventProducer;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    private static final long OWNER_ID = 10L;
    private static final long ORDER_ID = 100L;

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private OrderEventProducer eventProducer;
    @Mock
    private ProcessedEventService processedEventService;

    private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(orderRepository, eventProducer, processedEventService,
                new SagaProperties(), new ObjectMapper());
    }

    private OrderEntity order(OrderStatus status) {
        return OrderEntity.builder().id(ORDER_ID).userId(OWNER_ID).userName("owner")
                .totalAmount(1000L).status(status).build();
    }

    private static void assertError(Runnable call, ErrorCode expected) {
        assertThatThrownBy(call::run)
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(expected);
    }

    // ─── IDOR ──────────────────────────────────────────────────────────────────

    @Test
    void getOrderById_donNguoiKhac_tra404() {
        when(orderRepository.findByIdAndUserId(ORDER_ID, 99L)).thenReturn(Optional.empty());

        assertError(() -> orderService.getOrderById(Caller.of(99L, "other", "USER"), ORDER_ID), ErrorCode.ORDER_NOT_FOUND);
    }

    @Test
    void getOrderById_admin_xemDuocDonBatKy() {
        when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order(OrderStatus.PENDING)));

        assertThat(orderService.getOrderById(Caller.of(1L, "admin", "ROLE_ADMIN"), ORDER_ID).getOrderId())
                .isEqualTo(ORDER_ID);
    }

    @Test
    void cancelOrder_khongPhaiChuDon_tra404() {
        when(orderRepository.findByIdForUpdate(ORDER_ID)).thenReturn(Optional.of(order(OrderStatus.STOCK_RESERVED)));

        assertError(() -> orderService.cancelOrder(ORDER_ID, 99L), ErrorCode.ORDER_NOT_FOUND);
        verify(eventProducer, never()).publishOrderCancelled(any());
    }

    @Test
    void payOrder_khongPhaiChuDon_tra404() {
        when(orderRepository.findByIdForUpdate(ORDER_ID)).thenReturn(Optional.of(order(OrderStatus.STOCK_RESERVED)));

        assertError(() -> orderService.payOrder(ORDER_ID, 99L, new PaymentRequest()), ErrorCode.ORDER_NOT_FOUND);
    }

    // ─── State machine ─────────────────────────────────────────────────────────

    @Test
    void cancelOrder_khiPending_chuyenCancelled_vaPhatOrderCancelled() {
        OrderEntity order = order(OrderStatus.PENDING);
        when(orderRepository.findByIdForUpdate(ORDER_ID)).thenReturn(Optional.of(order));

        orderService.cancelOrder(ORDER_ID, OWNER_ID);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order.getFailReason()).isEqualTo(OrderFailReason.CANCELLED_BY_USER);
        verify(eventProducer).publishOrderCancelled(any(OrderCancelledEvent.class));
    }

    @Test
    void cancelOrder_daHoanTat_tra409() {
        when(orderRepository.findByIdForUpdate(ORDER_ID)).thenReturn(Optional.of(order(OrderStatus.COMPLETED)));

        assertError(() -> orderService.cancelOrder(ORDER_ID, OWNER_ID), ErrorCode.ORDER_ALREADY_COMPLETED);
    }

    @Test
    void payOrder_donHetHan_traOrderExpired() {
        when(orderRepository.findByIdForUpdate(ORDER_ID)).thenReturn(Optional.of(order(OrderStatus.EXPIRED)));

        assertError(() -> orderService.payOrder(ORDER_ID, OWNER_ID, new PaymentRequest()), ErrorCode.ORDER_EXPIRED);
    }

    @Test
    void payOrder_quaReservedUntil_traOrderExpired() {
        OrderEntity order = order(OrderStatus.STOCK_RESERVED);
        order.setReservedUntil(Instant.now().minusSeconds(1));
        when(orderRepository.findByIdForUpdate(ORDER_ID)).thenReturn(Optional.of(order));

        assertError(() -> orderService.payOrder(ORDER_ID, OWNER_ID, new PaymentRequest()), ErrorCode.ORDER_EXPIRED);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.STOCK_RESERVED);
    }

    @Test
    void payOrder_dangChoGiuHang_traReservationPending() {
        when(orderRepository.findByIdForUpdate(ORDER_ID)).thenReturn(Optional.of(order(OrderStatus.PENDING)));

        assertError(() -> orderService.payOrder(ORDER_ID, OWNER_ID, new PaymentRequest()), ErrorCode.ORDER_RESERVATION_PENDING);
    }

    @Test
    void createOrder_nguoiBan_biChan() {
        assertError(() -> orderService.createOrder(Caller.of(5L, "seller", "SELLER_VENDOR"), new OrderCreateRequest()),
                ErrorCode.ORDER_SELLER_NOT_ALLOWED);
        verify(orderRepository, never()).save(any());
    }

    // ─── Idempotent consumer ───────────────────────────────────────────────────

    @Test
    void handleStockReserved_eventTrung_boQua() {
        StockReservedEvent event = new StockReservedEvent();
        event.setEventId("evt-1");
        event.setOrderId(ORDER_ID);
        when(processedEventService.markIfNew(anyString(), anyString())).thenReturn(false);

        orderService.handleStockReserved(event);

        verify(orderRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void handleStockReserved_donDaHuy_khongDoiTrangThai() {
        OrderEntity order = order(OrderStatus.CANCELLED);
        StockReservedEvent event = new StockReservedEvent();
        event.setEventId("evt-2");
        event.setOrderId(ORDER_ID);
        when(processedEventService.markIfNew(anyString(), anyString())).thenReturn(true);
        when(orderRepository.findByIdForUpdate(ORDER_ID)).thenReturn(Optional.of(order));

        orderService.handleStockReserved(event);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order.getReservedUntil()).isNull();
    }

    @Test
    void handleStockReserved_pending_ganReservedUntil() {
        OrderEntity order = order(OrderStatus.PENDING);
        StockReservedEvent event = new StockReservedEvent();
        event.setEventId("evt-3");
        event.setOrderId(ORDER_ID);
        when(processedEventService.markIfNew(anyString(), anyString())).thenReturn(true);
        when(orderRepository.findByIdForUpdate(ORDER_ID)).thenReturn(Optional.of(order));

        orderService.handleStockReserved(event);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.STOCK_RESERVED);
        assertThat(order.getReservedUntil()).isAfter(Instant.now());
    }
}
