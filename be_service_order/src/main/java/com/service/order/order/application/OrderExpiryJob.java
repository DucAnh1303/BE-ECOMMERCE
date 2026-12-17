package com.service.order.order.application;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Quét định kỳ các đơn quá hạn giữ hàng / chờ product quá lâu, chuyển EXPIRED
 * và phát order.expired để product hoàn kho. User đặt lại bằng đơn mới.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderExpiryJob {

    private final OrderService orderService;

    @Scheduled(fixedDelayString = "${app.saga.sweep-interval:30s}", initialDelayString = "${app.saga.sweep-interval:30s}")
    public void sweep() {
        try {
            int expired = orderService.expireOverdueOrders();
            if (expired > 0) {
                log.info("[Saga][Expire] Đã chuyển {} đơn sang EXPIRED", expired);
            }
        } catch (Exception e) {
            log.error("[Saga][Expire] Lỗi khi quét đơn hết hạn", e);
        }
    }
}
