package com.service.product.messaging.outbox;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;

public interface OutboxEventRepository extends JpaRepository<OutboxEventEntity, Long> {

    /**
     * Lấy một lô event chờ gửi, khoá dòng bằng SELECT ... FOR UPDATE SKIP LOCKED
     * (lock timeout -2 = SKIP LOCKED trong Hibernate) để nhiều instance không gửi trùng.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    @Query("select o from OutboxEventEntity o where o.status = :status order by o.id asc")
    List<OutboxEventEntity> lockBatch(@Param("status") OutboxStatus status, Pageable pageable);

    @Modifying
    @Query("delete from OutboxEventEntity o where o.status = :status and o.sentAt < :before")
    int deleteSentBefore(@Param("status") OutboxStatus status, @Param("before") Instant before);
}
