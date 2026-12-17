package com.service.product.stock.application;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Định kỳ tự hoàn kho cho reservation quá {@code expiresAt} mà vẫn RESERVED
 * (order chết hoặc mất event order.expired), rồi báo order qua order.stock.released.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReservationSweeper {

    private final StockService stockService;

    @Scheduled(fixedDelayString = "${app.saga.sweep-interval:30s}", initialDelayString = "${app.saga.sweep-interval:30s}")
    public void sweep() {
        try {
            int released = stockService.releaseExpiredReservations();
            if (released > 0) {
                log.info("[Stock] Sweeper đã thu hồi {} reservation quá hạn", released);
            }
        } catch (Exception e) {
            log.error("[Stock] Lỗi khi quét reservation quá hạn", e);
        }
    }
}
