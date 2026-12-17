package com.service.product.stock.infrastructure;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import com.service.product.stock.domain.StockReservationEntity;
import com.service.product.stock.domain.StockReservationStatus;

import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;

public interface StockReservationRepository extends JpaRepository<StockReservationEntity, Long> {

    Optional<StockReservationEntity> findByOrderId(Long orderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from StockReservationEntity r where r.orderId = :orderId")
    Optional<StockReservationEntity> findByOrderIdForUpdate(@Param("orderId") Long orderId);

    /** Reservation quá hạn (SKIP LOCKED để nhiều instance không xử lý trùng). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    @Query("select r from StockReservationEntity r where r.status = :status and r.expiresAt < :now order by r.id asc")
    List<StockReservationEntity> lockExpired(@Param("status") StockReservationStatus status,
                                             @Param("now") Instant now, Pageable pageable);
}
