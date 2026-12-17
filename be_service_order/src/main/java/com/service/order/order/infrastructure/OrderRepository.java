package com.service.order.order.infrastructure;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.service.order.order.domain.OrderEntity;
import com.service.order.order.domain.OrderStatus;

import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;

@Repository
public interface OrderRepository extends JpaRepository<OrderEntity, Long> {

    Page<OrderEntity> findByUserId(Long userId, Pageable pageable);

    Optional<OrderEntity> findByIdAndUserId(Long id, Long userId);

    /**
     * Khoá đơn khi chuyển trạng thái để consumer Kafka, job hết hạn và API của user
     * không ghi đè lên nhau.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from OrderEntity o where o.id = :id")
    Optional<OrderEntity> findByIdForUpdate(@Param("id") Long id);

    /** Đơn đang giữ hàng đã quá hạn thanh toán (SKIP LOCKED: nhiều instance không xử lý trùng). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    @Query("select o from OrderEntity o where o.status in :statuses and o.reservedUntil < :now order by o.id asc")
    List<OrderEntity> lockReservationExpired(@Param("statuses") Collection<OrderStatus> statuses,
                                             @Param("now") Instant now, Pageable pageable);

    /** Đơn PENDING chờ product phản hồi quá lâu. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    @Query("select o from OrderEntity o where o.status = :status and o.createTime < :before order by o.id asc")
    List<OrderEntity> lockStalePending(@Param("status") OrderStatus status,
                                       @Param("before") LocalDateTime before, Pageable pageable);
}
