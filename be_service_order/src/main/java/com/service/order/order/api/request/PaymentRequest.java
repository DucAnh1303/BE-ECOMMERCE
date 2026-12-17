package com.service.order.order.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Thanh toán đơn hàng từ client.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentRequest {

    /** VNPAY, MOMO, BANK_TRANSFER, COD, CREDIT_CARD, QR_PAY */
    @NotBlank(message = "{validation.not_blank}")
    @Pattern(regexp = "(?i)VNPAY|MOMO|BANK_TRANSFER|COD|CREDIT_CARD|QR_PAY", message = "{validation.payment_method}")
    private String paymentMethod;

    /** Mã ngân hàng (VNPAY / BANK_TRANSFER: NCB, VCB, MB...) */
    @Size(max = 20, message = "{validation.size_max}")
    private String bankCode;

    /** Số tài khoản / số thẻ giả lập. Không ghi log. */
    @Size(max = 34, message = "{validation.size_max}")
    private String accountNumber;

    /**
     * Giả lập thanh toán thành công ngay (test nhanh). Mặc định false: đơn chuyển PAYMENT_PENDING
     * và chờ {@code /confirm-payment}.
     */
    private Boolean mockAutoConfirm;

    @Size(max = 500, message = "{validation.size_max}")
    private String note;
}
