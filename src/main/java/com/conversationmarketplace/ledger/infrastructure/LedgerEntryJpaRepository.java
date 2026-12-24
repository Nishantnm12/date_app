package com.conversationmarketplace.ledger.infrastructure;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface LedgerEntryJpaRepository extends JpaRepository<LedgerEntryEntity, UUID> {
    List<LedgerEntryEntity> findByJournalIdOrderByLineNoAsc(UUID journalId);

    List<LedgerEntryEntity> findByAccountId(UUID accountId);

    Page<LedgerEntryEntity> findByAccountIdInOrderByCreatedAtDescIdDesc(Collection<UUID> accountIds, Pageable pageable);

    @Query(value = "SELECT COALESCE(SUM(CASE WHEN side = 'DEBIT' THEN amount_paise ELSE -amount_paise END), 0) FROM platform.ledger_entries", nativeQuery = true)
    long sumNetDebitMinusCreditPaise();
}
