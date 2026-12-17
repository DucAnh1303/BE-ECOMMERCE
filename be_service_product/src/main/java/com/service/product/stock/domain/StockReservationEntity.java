package com.service.product.stock.domain;

import java.time.Instant;

import com.service.product.common.persistence.BaseEntity;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Bản ghi giữ hàng của một đơn (mỗi orderId đúng một dòng — ràng buộc unique là chốt
 * chặn cuối cùng chống trừ kho 2 lần). Danh sách sản phẩm đã trừ lưu dạng JSON
 * {@code [{"productId":1,"quantity":2}]} để hoàn kho đúng số đã trừ.
 */
@Entity
@Table(name = "tb_stock_reservation", indexes = {
        @Index(name = "idx_reservation_status_expires", columnList = "status, expires_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockReservationEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id", nullable = false, unique = true)
    private Long orderId;

    @Column(name = "user_id")
    private Long userId;

    // VARCHAR thay vì ENUM của MySQL: thêm giá trị enum mới không cần ALTER bảng
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", nullable = false, length = 20)
    private StockReservationStatus status;

    @Column(name = "items", columnDefinition = "TEXT")
    private String items;

    /** Mã lý do khi FAILED/REJECTED/RELEASED/EXPIRED */
    @Column(name = "reason_code", length = 50)
    private String reasonCode;

    /** Quá thời điểm này mà vẫn RESERVED thì sweeper tự hoàn kho */
    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "released_at")
    private Instant releasedAt;
}
