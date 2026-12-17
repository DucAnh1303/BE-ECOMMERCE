package com.service.product.stock.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.service.product.config.SagaProperties;
import com.service.product.messaging.SagaTopics;
import com.service.product.messaging.event.OrderCreatedEvent;
import com.service.product.messaging.event.OrderOutcomeEvent;
import com.service.product.messaging.event.StockFailedEvent;
import com.service.product.messaging.idempotency.ProcessedEventService;
import com.service.product.messaging.outbox.OutboxService;
import com.service.product.product.domain.ProductEntity;
import com.service.product.product.infrastructure.ProductRepository;
import com.service.product.stock.domain.StockReservationEntity;
import com.service.product.stock.domain.StockReservationStatus;
import com.service.product.stock.infrastructure.StockReservationRepository;

@ExtendWith(MockitoExtension.class)
class StockServiceTest {

    private static final long ORDER_ID = 100L;

    @Mock
    private ProductRepository productRepository;
    @Mock
    private StockReservationRepository reservationRepository;
    @Mock
    private OutboxService outboxService;
    @Mock
    private ProcessedEventService processedEventService;

    private StockService stockService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        stockService = new StockService(productRepository, reservationRepository, outboxService,
                processedEventService, new SagaProperties(), objectMapper);
    }

    private static ProductEntity product(long id, long price, int stock) {
        return ProductEntity.builder().id(id).proName("P" + id).proPrice(price).proStock(stock).build();
    }

    private static OrderCreatedEvent created(Long productId, int qty, long unitPrice) {
        return new OrderCreatedEvent("evt-created", ORDER_ID, 10L,
                List.of(new OrderCreatedEvent.OrderItemEvent(productId, "P", qty, unitPrice)), unitPrice * qty);
    }

    private StockReservationEntity savedReservation() {
        ArgumentCaptor<StockReservationEntity> captor = ArgumentCaptor.forClass(StockReservationEntity.class);
        verify(reservationRepository).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void reserve_duHang_truKhoVaGhiReserved() {
        ProductEntity p = product(1L, 1000L, 5);
        when(processedEventService.markIfNew(anyString(), anyString())).thenReturn(true);
        when(reservationRepository.findByOrderId(ORDER_ID)).thenReturn(Optional.empty());
        when(productRepository.findAllByIdInForUpdate(any())).thenReturn(List.of(p));

        stockService.reserveStock(created(1L, 2, 1000L));

        assertThat(p.getProStock()).isEqualTo(3);
        assertThat(savedReservation().getStatus()).isEqualTo(StockReservationStatus.RESERVED);
        verify(outboxService).enqueue(eq(SagaTopics.STOCK_RESERVED), eq(ORDER_ID), any());
    }

    @Test
    void reserve_eventTrung_khongTruKhoLan2() {
        when(processedEventService.markIfNew(anyString(), anyString())).thenReturn(false);

        stockService.reserveStock(created(1L, 2, 1000L));

        verify(productRepository, never()).findAllByIdInForUpdate(any());
        verify(outboxService, never()).enqueue(anyString(), any(), any());
    }

    @Test
    void reserve_daCoReservation_vdHuyDenTruoc_khongTruKho() {
        when(processedEventService.markIfNew(anyString(), anyString())).thenReturn(true);
        when(reservationRepository.findByOrderId(ORDER_ID)).thenReturn(Optional.of(
                StockReservationEntity.builder().orderId(ORDER_ID).status(StockReservationStatus.REJECTED).build()));

        stockService.reserveStock(created(1L, 2, 1000L));

        verify(productRepository, never()).findAllByIdInForUpdate(any());
    }

    @Test
    void reserve_giaDaDoi_failPriceChanged_khongTruKho() {
        ProductEntity p = product(1L, 1200L, 5);
        when(processedEventService.markIfNew(anyString(), anyString())).thenReturn(true);
        when(reservationRepository.findByOrderId(ORDER_ID)).thenReturn(Optional.empty());
        when(productRepository.findAllByIdInForUpdate(any())).thenReturn(List.of(p));

        stockService.reserveStock(created(1L, 2, 1000L));

        assertThat(p.getProStock()).isEqualTo(5);
        assertThat(savedReservation().getStatus()).isEqualTo(StockReservationStatus.FAILED);
        ArgumentCaptor<Object> event = ArgumentCaptor.forClass(Object.class);
        verify(outboxService).enqueue(eq(SagaTopics.STOCK_FAILED), eq(ORDER_ID), event.capture());
        assertThat(((StockFailedEvent) event.getValue()).getReasonCode()).isEqualTo(StockService.REASON_PRICE_CHANGED);
    }

    @Test
    void reserve_khongDuHang_failOutOfStock() {
        ProductEntity p = product(1L, 1000L, 1);
        when(processedEventService.markIfNew(anyString(), anyString())).thenReturn(true);
        when(reservationRepository.findByOrderId(ORDER_ID)).thenReturn(Optional.empty());
        when(productRepository.findAllByIdInForUpdate(any())).thenReturn(List.of(p));

        stockService.reserveStock(created(1L, 2, 1000L));

        assertThat(p.getProStock()).isEqualTo(1);
        ArgumentCaptor<Object> event = ArgumentCaptor.forClass(Object.class);
        verify(outboxService).enqueue(eq(SagaTopics.STOCK_FAILED), eq(ORDER_ID), event.capture());
        assertThat(((StockFailedEvent) event.getValue()).getReasonCode()).isEqualTo(StockService.REASON_OUT_OF_STOCK);
    }

    @Test
    void release_denTruocOrderCreated_ghiRejected() {
        when(processedEventService.markIfNew(anyString(), anyString())).thenReturn(true);
        when(reservationRepository.findByOrderIdForUpdate(ORDER_ID)).thenReturn(Optional.empty());

        stockService.releaseStock(new OrderOutcomeEvent("evt-cancel", ORDER_ID, 10L, "CANCELLED_BY_USER"),
                SagaTopics.ORDER_CANCELLED);

        assertThat(savedReservation().getStatus()).isEqualTo(StockReservationStatus.REJECTED);
        verify(productRepository, never()).findAllByIdInForUpdate(any());
    }

    @Test
    void release_khiReserved_hoanKhoDungMotLan() throws Exception {
        ProductEntity p = product(1L, 1000L, 3);
        StockReservationEntity reservation = StockReservationEntity.builder()
                .orderId(ORDER_ID).status(StockReservationStatus.RESERVED)
                .items(objectMapper.writeValueAsString(List.of(new StockService.ReservedItem(1L, 2))))
                .build();
        when(processedEventService.markIfNew(anyString(), anyString())).thenReturn(true);
        when(reservationRepository.findByOrderIdForUpdate(ORDER_ID)).thenReturn(Optional.of(reservation));
        when(productRepository.findAllByIdInForUpdate(any())).thenReturn(List.of(p));
        OrderOutcomeEvent cancelled = new OrderOutcomeEvent("evt-cancel", ORDER_ID, 10L, "CANCELLED_BY_USER");
        OrderOutcomeEvent expired = new OrderOutcomeEvent("evt-expired", ORDER_ID, 10L, "RESERVATION_EXPIRED");

        stockService.releaseStock(cancelled, SagaTopics.ORDER_CANCELLED);
        // order.expired đến sau (khác eventId): reservation đã RELEASED nên không cộng kho lần 2
        stockService.releaseStock(expired, SagaTopics.ORDER_EXPIRED);

        assertThat(p.getProStock()).isEqualTo(5);
        assertThat(reservation.getStatus()).isEqualTo(StockReservationStatus.RELEASED);
    }

    @Test
    void release_daConfirmed_khongHoanKho() {
        StockReservationEntity reservation = StockReservationEntity.builder()
                .orderId(ORDER_ID).status(StockReservationStatus.CONFIRMED).build();
        when(processedEventService.markIfNew(anyString(), anyString())).thenReturn(true);
        when(reservationRepository.findByOrderIdForUpdate(ORDER_ID)).thenReturn(Optional.of(reservation));

        stockService.releaseStock(new OrderOutcomeEvent("evt-x", ORDER_ID, 10L, "PAYMENT_DECLINED"),
                SagaTopics.PAYMENT_FAILED);

        assertThat(reservation.getStatus()).isEqualTo(StockReservationStatus.CONFIRMED);
        verify(productRepository, never()).findAllByIdInForUpdate(any());
    }
}
