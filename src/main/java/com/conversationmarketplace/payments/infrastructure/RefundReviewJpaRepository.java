package com.conversationmarketplace.payments.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RefundReviewJpaRepository extends JpaRepository<RefundReviewEntity, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM RefundReviewEntity r WHERE r.id = :id")
    Optional<RefundReviewEntity> findByIdForUpdate(@Param("id") UUID id);

    List<RefundReviewEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
