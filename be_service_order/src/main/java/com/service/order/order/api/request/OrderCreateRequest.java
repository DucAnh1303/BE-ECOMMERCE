package com.service.order.order.api.request;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * Tạo đơn hàng. {@code unitPrice} là giá client đã thấy: product-service so lại với giá hiện tại
 * khi giữ hàng, lệch thì đơn {@code STOCK_FAILED} với lý do {@code PRICE_CHANGED}.
 */
@Getter
@Setter
public class OrderCreateRequest {

    @NotEmpty(message = "{validation.not_empty}")
    @Size(max = 50, message = "{validation.list_size}")
    @Valid
    private List<OrderItemRequest> items;

    @NotBlank(message = "{validation.not_blank}")
    @Size(max = 500, message = "{validation.size_max}")
    private String shippingAddress;

    @Size(max = 1000, message = "{validation.size_max}")
    private String note;

    @Getter
    @Setter
    public static class OrderItemRequest {

        @NotNull(message = "{validation.not_null}")
        @Positive(message = "{validation.positive}")
        private Long productId;

        @NotBlank(message = "{validation.not_blank}")
        @Size(max = 255, message = "{validation.size_max}")
        private String productName;

        @NotNull(message = "{validation.not_null}")
        @Min(value = 1, message = "{validation.min}")
        @Max(value = 1000, message = "{validation.max}")
        private Integer quantity;

        @NotNull(message = "{validation.not_null}")
        @PositiveOrZero(message = "{validation.positive_or_zero}")
        private Long unitPrice;
    }
}
