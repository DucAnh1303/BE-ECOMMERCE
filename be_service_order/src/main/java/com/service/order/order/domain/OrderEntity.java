package com.service.order.order.domain;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Bảng đơn hàng chính. Mỗi Order có nhiều OrderItem (chi tiết sản phẩm đặt
 * mua).
 */
@Entity
@Table(name = "tb_order", indexes = {
        @Index(name = "idx_order_user_time", columnList = "userId, create_time"),
        @Index(name = "idx_order_status_reserved", columnList = "status, reserved_until")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * userId lấy từ header X-User-Id do Gateway inject
     */
    @Column(nullable = false)
    private Long userId;

    /**
     * userName lấy từ header X-User-Name do Gateway inject
     */
    @Column(nullable = false)
    private String userName;

    /**
     * Tổng tiền đơn hàng
     */
    @Column(nullable = false)
    private Long totalAmount;

    /**
     * Trạng thái hiện tại của đơn hàng trong Saga
     */
    // VARCHAR thay vì ENUM của MySQL. DB cũ đã có cột ENUM: chạy tay
    // ALTER TABLE tb_order MODIFY status VARCHAR(50) NOT NULL; (xem CLAUDE.md)
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", length = 50, nullable = false)
    @Builder.Default
    private OrderStatus status = OrderStatus.PENDING;

    /**
     * Phương thức thanh toán (VNPAY, MOMO, CREDIT_CARD, BANK_TRANSFER, COD...)
     */
    @Column(name = "payment_method", length = 50)
    private String paymentMethod;

    /**
     * Mã giao dịch thanh toán từ cổng thanh toán
     */
    @Column(name = "transaction_id", length = 100)
    private String transactionId;

    /**
     * Số tiền thực tế đã thanh toán
     */
    @Column(name = "paid_amount")
    private Long paidAmount;

    /**
     * Thời điểm thanh toán thành công
     */
    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    /**
     * Mã lý do thất bại/huỷ (OUT_OF_STOCK, PRICE_CHANGED, RESERVATION_EXPIRED,
     * CANCELLED_BY_USER, PAYMENT_DECLINED...). FE hiển thị theo mã.
     */
    @Column(length = 500)
    private String failReason;

    /**
     * Tham số của lý do thất bại (JSON), ví dụ {"productId":5,"available":2}.
     */
    @Column(name = "fail_params", length = 1000)
    private String failParams;

    /**
     * Hạn giữ hàng: quá thời điểm này mà chưa thanh toán thì đơn chuyển EXPIRED
     * và hàng được hoàn kho. Gán khi nhận order.stock.reserved.
     */
    @Column(name = "reserved_until")
    private Instant reservedUntil;

    /**
     * Cổng thanh toán báo đã trừ tiền nhưng đơn đã hết hạn/huỷ → cần hoàn tiền thủ công.
     * Cột mới nên nullable; null coi như false.
     */
    @Column(name = "refund_required")
    private Boolean refundRequired;

    /**
     * Địa chỉ giao hàng
     */
    @Column(nullable = false)
    private String shippingAddress;

    /**
     * Ghi chú của khách hàng
     */
    private String note;

    /**
     * Danh sách sản phẩm trong đơn – cascade để tự động save/delete
     */
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<OrderItemEntity> items = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "create_time", nullable = false, updatable = false)
    private LocalDateTime createTime;

    @UpdateTimestamp
    @Column(name = "update_time", nullable = false)
    private LocalDateTime updateTime;
}
