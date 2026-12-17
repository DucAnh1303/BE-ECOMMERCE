package com.service.product.stock.api.request;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Request kiểm tra nhanh tồn kho trước khi đặt hàng (chỉ đọc).
 */
@Getter
@Setter
@NoArgsConstructor
public class CheckStockRequest {

    @NotEmpty(message = "{validation.not_empty}")
    @Size(max = 100, message = "{validation.list_size}")
    private List<@Valid Item> items;

    @Getter
    @Setter
    @NoArgsConstructor
    public static class Item {

        @NotNull(message = "{validation.not_null}")
        @Positive(message = "{validation.positive}")
        private Long productId;

        @NotNull(message = "{validation.not_null}")
        @Positive(message = "{validation.positive}")
        @Max(value = 10000, message = "{validation.max}")
        private Integer quantity;
    }
}
