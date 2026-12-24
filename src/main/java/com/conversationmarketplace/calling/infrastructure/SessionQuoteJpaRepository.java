package com.conversationmarketplace.calling.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

public interface SessionQuoteJpaRepository extends JpaRepository<SessionQuoteEntity, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select q from SessionQuoteEntity q where q.id = :id and q.customerId = :customerId")
    Optional<SessionQuoteEntity> findByIdAndCustomerIdForUpdate(UUID id, UUID customerId);
}
