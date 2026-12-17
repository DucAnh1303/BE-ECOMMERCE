package com.service.product.stock.api.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Response kiểm tra tồn kho.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CheckStockResponse {

    private Boolean allAvailable;
    private List<ItemAvailability> items;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ItemAvailability {
        private Long productId;
        private String productName;
        private Integer requestedQuantity;
        private Integer currentStock;
        /** Giá hiện tại, FE dùng để cập nhật giỏ trước khi đặt */
        private Long currentPrice;
        private Boolean isAvailable;
        /** null nếu đủ hàng; OUT_OF_STOCK hoặc PRODUCT_NOT_FOUND */
        private String reasonCode;
    }
}
