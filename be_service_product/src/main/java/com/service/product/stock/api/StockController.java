package com.service.product.stock.api;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.service.product.stock.application.StockService;
import com.service.product.stock.api.request.CheckStockRequest;
import com.service.product.stock.api.response.CheckStockResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * Tồn kho. Giữ/hoàn kho chỉ diễn ra qua saga Kafka (StockService), không có REST
 * để tránh client tự trừ hoặc cộng kho.
 */
@RestController
@RequestMapping("/api/v1/product/stock")
@RequiredArgsConstructor
@Tag(name = "Product Stock")
public class StockController {

    private final StockService stockService;

    /**
     * POST /api/v1/product/stock/check — kiểm tra nhanh tồn kho và giá hiện tại
     * trước khi đặt hàng (không trừ kho). Mọi user đã đăng nhập.
     */
    @PostMapping("/check")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Kiểm tra tồn kho và giá hiện tại (không trừ kho)")
    public ResponseEntity<CheckStockResponse> checkStock(@Valid @RequestBody CheckStockRequest request) {
        return ResponseEntity.ok(stockService.checkStockApi(request));
    }
}
