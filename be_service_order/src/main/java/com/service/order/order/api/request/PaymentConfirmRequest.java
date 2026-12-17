package com.service.order.order.api.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Xác nhận thanh toán (webhook / IPN của cổng thanh toán hoặc admin).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentConfirmRequest {

    /** Mã giao dịch của cổng thanh toán (VNPAY txnRef, Momo transId) */
    @Size(max = 100, message = "{validation.size_max}")
    private String transactionId;

    /** Số tiền đã thanh toán thực tế (VND) */
    @PositiveOrZero(message = "{validation.positive_or_zero}")
    private Long paidAmount;

    @Size(max = 30, message = "{validation.size_max}")
    private String paymentMethod;

    /** true = thành công, false = thất bại */
    @NotNull(message = "{validation.not_null}")
    private Boolean success;

    @Size(max = 500, message = "{validation.size_max}")
    private String failReason;
}
