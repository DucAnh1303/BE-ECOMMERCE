package com.service.order.order.api.response;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.service.order.order.domain.OrderEntity;
import com.service.order.order.domain.OrderStatus;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Response trả về thông tin đơn hàng.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderResponse {

    private Long orderId;
    private Long userId;
    private String userName;
    private OrderStatus status;
    private Long totalAmount;
    private String shippingAddress;
    private String note;
    /** Mã lý do thất bại/kết thúc (OUT_OF_STOCK, PRICE_CHANGED, RESERVATION_EXPIRED, CANCELLED_BY_USER...) */
    private String failReason;

    /** Tham số của failReason, ví dụ {"productId": 5, "available": 2} */
    private Map<String, Object> failParams;

    /** Hạn giữ hàng (UTC). Quá hạn mà chưa thanh toán thì đơn chuyển EXPIRED */
    private Instant reservedUntil;

    /** Cổng thanh toán báo đã trừ tiền nhưng đơn đã hết hạn/huỷ: cần hoàn tiền */
    private Boolean refundRequired;
    private String paymentMethod;
    private String transactionId;
    private Long paidAmount;
    private LocalDateTime paidAt;
    private List<OrderItemResponse> items;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    /**
     * Thông báo mô tả trạng thái hiện tại cho client
     */
    private String statusMessage;

    /**
     * Dữ liệu Mock thanh toán giả lập cho môi trường Test (URL thanh toán, chuỗi QR...)
     */
    private MockPaymentInfo mockPaymentInfo;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MockPaymentInfo {
        private String paymentUrl;
        private String qrCodeData;
        private String deepLink;
        private String testInstruction;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrderItemResponse {

        private Long productId;
        private String productName;
        private Integer quantity;
        private Long unitPrice;
        private Long subtotal;
    }

    public static OrderResponse from(OrderEntity entity) {
        List<OrderItemResponse> items = entity.getItems().stream()
                .map(item -> OrderItemResponse.builder()
                .productId(item.getProductId())
                .productName(item.getProductName())
                .quantity(item.getQuantity())
                .unitPrice(item.getUnitPrice())
                .subtotal(item.getSubtotal())
                .build())
                .collect(Collectors.toList());

        return OrderResponse.builder()
                .orderId(entity.getId())
                .userId(entity.getUserId())
                .userName(entity.getUserName())
                .status(entity.getStatus())
                .totalAmount(entity.getTotalAmount())
                .shippingAddress(entity.getShippingAddress())
                .note(entity.getNote())
                .failReason(entity.getFailReason())
                .failParams(parseParams(entity.getFailParams()))
                .reservedUntil(entity.getReservedUntil())
                .refundRequired(Boolean.TRUE.equals(entity.getRefundRequired()))
                .paymentMethod(entity.getPaymentMethod())
                .transactionId(entity.getTransactionId())
                .paidAmount(entity.getPaidAmount())
                .paidAt(entity.getPaidAt())
                .items(items)
                .createTime(entity.getCreateTime())
                .updateTime(entity.getUpdateTime())
                .statusMessage(resolveStatusMessage(entity.getStatus()))
                .build();
    }

    private static final ObjectMapper PARAMS_MAPPER = new ObjectMapper();

    private static Map<String, Object> parseParams(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return PARAMS_MAPPER.readValue(json, new TypeReference<Map<String, Object>>() { });
        } catch (Exception e) {
            return null;
        }
    }

    private static String resolveStatusMessage(OrderStatus status) {
        return switch (status) {
            case PENDING -> "Đơn hàng vừa được tạo, đang giữ hàng...";
            case STOCK_RESERVED -> "Đã giữ hàng. Vui lòng thanh toán trước khi hết thời gian giữ hàng.";
            case PAYMENT_PENDING -> "Đang chờ xác nhận thanh toán từ cổng thanh toán...";
            case COMPLETED -> "Đơn hàng đã được thanh toán và xác nhận thành công!";
            case STOCK_FAILED -> "Không giữ được hàng cho đơn này.";
            case PAYMENT_FAILED -> "Thanh toán thất bại, hàng đã được hoàn lại kho.";
            case CANCELLED -> "Đơn hàng đã bị hủy, hàng đã được hoàn lại kho.";
            case EXPIRED -> "Đơn hàng đã hết thời gian giữ hàng, vui lòng đặt lại.";
        };
    }
}
