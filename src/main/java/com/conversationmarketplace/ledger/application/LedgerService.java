package com.conversationmarketplace.ledger.application;

import com.conversationmarketplace.ledger.contracts.AccountType;
import com.conversationmarketplace.ledger.contracts.EntrySide;
import com.conversationmarketplace.ledger.contracts.LedgerContract;
import com.conversationmarketplace.ledger.domain.LedgerMath;
import com.conversationmarketplace.ledger.infrastructure.*;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.EventOutbox;
import com.conversationmarketplace.platform.contracts.OutboxEvent;
import com.conversationmarketplace.platform.contracts.SensitiveDataProtector;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class LedgerService implements LedgerContract {
    private final FinancialAccountJpaRepository accountRepository;
    private final JournalJpaRepository journalRepository;
    private final LedgerEntryJpaRepository entryRepository;
    private final AccountBalanceJpaRepository balanceRepository;
    private final SessionSettlementJpaRepository settlementRepository;
    private final SensitiveDataProtector dataProtector;
    private final EventOutbox outbox;
    private final Clock clock = Clock.systemUTC();

    public LedgerService(
            FinancialAccountJpaRepository accountRepository,
            JournalJpaRepository journalRepository,
            LedgerEntryJpaRepository entryRepository,
            AccountBalanceJpaRepository balanceRepository,
            SessionSettlementJpaRepository settlementRepository,
            SensitiveDataProtector dataProtector,
            EventOutbox outbox) {
        this.accountRepository = accountRepository;
        this.journalRepository = journalRepository;
        this.entryRepository = entryRepository;
        this.balanceRepository = balanceRepository;
        this.settlementRepository = settlementRepository;
        this.dataProtector = dataProtector;
        this.outbox = outbox;
    }

    @Override
    @Transactional
    public UUID getOrCreateUserAccount(UUID userId, String code, AccountType accountType, EntrySide normalSide) {
        var existing = accountRepository.findByOwnerUserIdAndCodeAndCurrency(userId, code, CURRENCY_INR);
        if (existing.isPresent()) {
            return existing.get().getId();
        }
        Instant now = clock.instant();
        FinancialAccountEntity account = accountRepository.save(new FinancialAccountEntity(
                UUID.randomUUID(), userId, code, CURRENCY_INR, accountType, normalSide, now));
        balanceRepository.save(new AccountBalanceEntity(account.getId(), now));
        return account.getId();
    }

    @Override
    @Transactional(readOnly = true)
    public UUID getSystemAccount(String code) {
        return accountRepository.findByOwnerUserIdIsNullAndCodeAndCurrency(code, CURRENCY_INR)
                .map(FinancialAccountEntity::getId)
                .orElseThrow(() -> new IllegalStateException("Missing system account: " + code));
    }

    @Override
    @Transactional
    public PostedJournalView postBalancedJournal(PostingRequest request) {
        return postInternal(request, null);
    }

    @Override
    @Transactional
    public PostedJournalView reverseJournal(UUID originalJournalId, String idempotencyKey, String reason) {
        JournalEntity original = journalRepository.findById(originalJournalId)
                .orElseThrow(() -> new ApiProblemException(404, "JOURNAL_NOT_FOUND", "Original journal not found."));
        if (original.getReversalOf() != null) {
            throw new ApiProblemException(409, "CANNOT_REVERSE_REVERSAL", "Cannot reverse a reversal journal.");
        }
        Optional<JournalEntity> alreadyReversed = journalRepository.findByReversalOf(originalJournalId);
        if (alreadyReversed.isPresent()) {
            JournalEntity existing = alreadyReversed.get();
            if (existing.getIdempotencyKey().equals(idempotencyKey)) {
                return toJournalView(existing, entryRepository.findByJournalIdOrderByLineNoAsc(existing.getId()));
            }
            throw new ApiProblemException(409, "JOURNAL_ALREADY_REVERSED", "Original journal has already been reversed.");
        }
        List<LedgerEntryEntity> origEntries = entryRepository.findByJournalIdOrderByLineNoAsc(originalJournalId);
        List<PostingLine> reversedLines = origEntries.stream()
                .map(e -> new PostingLine(
                        e.getAccountId(),
                        e.getSide() == EntrySide.DEBIT ? EntrySide.CREDIT : EntrySide.DEBIT,
                        e.getAmountPaise()))
                .toList();
        return postInternal(new PostingRequest(
                original.getBusinessType() + "_REVERSAL",
                original.getBusinessId(),
                idempotencyKey,
                original.getCurrency(),
                reason,
                reversedLines), originalJournalId);
    }

    private PostedJournalView postInternal(PostingRequest request, UUID reversalOf) {
        if (!CURRENCY_INR.equals(request.currency())) {
            throw new ApiProblemException(422, "UNSUPPORTED_CURRENCY", "Only INR ledger postings are supported.");
        }
        if (request.idempotencyKey() == null || request.idempotencyKey().isBlank()) {
            throw new ApiProblemException(400, "IDEMPOTENCY_KEY_REQUIRED", "Journal idempotency key is required.");
        }
        if (request.reason() == null || request.reason().isBlank()) {
            throw new ApiProblemException(400, "REASON_REQUIRED", "Journal posting reason is required.");
        }
        try {
            LedgerMath.validateBalancedLines(request.lines());
        } catch (ArithmeticException ex) {
            throw new ApiProblemException(422, "INTEGER_OVERFLOW", "Ledger amount overflows 64-bit integer paise.");
        } catch (IllegalArgumentException ex) {
            throw new ApiProblemException(422, ex.getMessage(), "Journal lines are invalid or unbalanced.");
        }

        String digest = computeRequestDigest(request, reversalOf);
        Optional<JournalEntity> existingOpt = journalRepository.findByIdempotencyKey(request.idempotencyKey());
        if (existingOpt.isPresent()) {
            JournalEntity existing = existingOpt.get();
            if (!existing.getRequestDigest().equals(digest)) {
                throw new ApiProblemException(409, "IDEMPOTENCY_CONFLICT", "Journal idempotency key conflict.");
            }
            return toJournalView(existing, entryRepository.findByJournalIdOrderByLineNoAsc(existing.getId()));
        }

        List<UUID> sortedAccountIds = request.lines().stream()
                .map(PostingLine::accountId)
                .distinct()
                .sorted()
                .toList();
        Map<UUID, FinancialAccountEntity> accountsById = accountRepository.findAllById(sortedAccountIds).stream()
                .collect(Collectors.toMap(FinancialAccountEntity::getId, Function.identity()));
        if (accountsById.size() != sortedAccountIds.size()) {
            throw new ApiProblemException(404, "FINANCIAL_ACCOUNT_NOT_FOUND", "One or more financial accounts do not exist.");
        }
        for (FinancialAccountEntity acc : accountsById.values()) {
            if (!CURRENCY_INR.equals(acc.getCurrency()) || !"ACTIVE".equals(acc.getStatus())) {
                throw new ApiProblemException(422, "ACCOUNT_INELIGIBLE", "Financial account is not active in INR.");
            }
        }

        Map<UUID, AccountBalanceEntity> lockedBalances = balanceRepository
                .findByAccountIdsForUpdateOrdered(sortedAccountIds).stream()
                .collect(Collectors.toMap(AccountBalanceEntity::getAccountId, Function.identity()));
        if (lockedBalances.size() != sortedAccountIds.size()) {
            throw new IllegalStateException("Missing account balance rows");
        }

        Instant now = clock.instant();
        JournalEntity journal = journalRepository.save(new JournalEntity(
                UUID.randomUUID(),
                request.businessType(),
                request.businessId(),
                request.idempotencyKey(),
                reversalOf,
                now,
                request.currency(),
                request.reason().trim(),
                digest,
                now));

        List<LedgerEntryEntity> savedEntries = new ArrayList<>(request.lines().size());
        int lineNo = 1;
        for (PostingLine line : request.lines()) {
            LedgerEntryEntity entry = entryRepository.save(new LedgerEntryEntity(
                    UUID.randomUUID(),
                    journal.getId(),
                    lineNo++,
                    line.accountId(),
                    line.side(),
                    line.amountPaise(),
                    request.currency(),
                    now));
            savedEntries.add(entry);
            AccountBalanceEntity bal = lockedBalances.get(line.accountId());
            if (line.side() == EntrySide.DEBIT) {
                bal.setDebitTotalPaise(Math.addExact(bal.getDebitTotalPaise(), line.amountPaise()));
            } else {
                bal.setCreditTotalPaise(Math.addExact(bal.getCreditTotalPaise(), line.amountPaise()));
            }
            bal.setUpdatedAt(now);
        }
        balanceRepository.saveAll(lockedBalances.values());

        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "journal",
                journal.getId(),
                reversalOf != null ? "ledger.journal_reversed" : "ledger.journal_posted",
                "{\"businessType\":\"" + request.businessType() + "\"}",
                now));

        return toJournalView(journal, savedEntries);
    }

    @Override
    @Transactional
    public SessionSettlementView recordSessionSettlement(
            UUID sessionId,
            UUID journalIdOrNull,
            long billableMs,
            long chargePaise,
            String calculationVersion,
            String evidenceDigest) {
        var existing = settlementRepository.findBySessionId(sessionId);
        if (existing.isPresent()) {
            return toSettlementView(existing.get());
        }
        SessionSettlementEntity saved = settlementRepository.save(new SessionSettlementEntity(
                UUID.randomUUID(), sessionId, journalIdOrNull, billableMs, chargePaise,
                calculationVersion, evidenceDigest, clock.instant()));
        return toSettlementView(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SessionSettlementView> findSessionSettlement(UUID sessionId) {
        return settlementRepository.findBySessionId(sessionId).map(this::toSettlementView);
    }

    private SessionSettlementView toSettlementView(SessionSettlementEntity s) {
        return new SessionSettlementView(
                s.getId(), s.getSessionId(), s.getJournalId(), s.getBillableMs(),
                s.getChargePaise(), s.getCalculationVersion(), s.getEvidenceDigest());
    }

    @Override
    @Transactional(readOnly = true)
    public AccountBalanceView getAccountBalance(UUID accountId) {
        FinancialAccountEntity account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ApiProblemException(404, "FINANCIAL_ACCOUNT_NOT_FOUND", "Financial account not found."));
        AccountBalanceEntity bal = balanceRepository.findById(accountId)
                .orElseThrow(() -> new IllegalStateException("Missing account balance"));
        return new AccountBalanceView(
                account.getId(),
                account.getCode(),
                account.getCurrency(),
                bal.getDebitTotalPaise(),
                bal.getCreditTotalPaise(),
                LedgerMath.netBalance(account.getNormalSide(), bal.getDebitTotalPaise(), bal.getCreditTotalPaise()));
    }

    @Override
    @Transactional
    public AccountBalanceView rebuildAccountBalance(UUID accountId) {
        FinancialAccountEntity account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ApiProblemException(404, "FINANCIAL_ACCOUNT_NOT_FOUND", "Financial account not found."));
        AccountBalanceEntity bal = balanceRepository.findByAccountIdForUpdate(accountId)
                .orElseThrow(() -> new IllegalStateException("Missing account balance"));
        long debit = 0L;
        long credit = 0L;
        for (LedgerEntryEntity entry : entryRepository.findByAccountId(accountId)) {
            if (entry.getSide() == EntrySide.DEBIT) {
                debit = Math.addExact(debit, entry.getAmountPaise());
            } else {
                credit = Math.addExact(credit, entry.getAmountPaise());
            }
        }
        bal.setDebitTotalPaise(debit);
        bal.setCreditTotalPaise(credit);
        bal.setUpdatedAt(clock.instant());
        balanceRepository.save(bal);
        return new AccountBalanceView(
                account.getId(), account.getCode(), account.getCurrency(), debit, credit,
                LedgerMath.netBalance(account.getNormalSide(), debit, credit));
    }

    @Override
    @Transactional(readOnly = true)
    public long getNetBalancePaise(UUID accountId) {
        return getAccountBalance(accountId).netBalancePaise();
    }

    @Override
    @Transactional(readOnly = true)
    public long totalLedgerImbalancePaise() {
        return entryRepository.sumNetDebitMinusCreditPaise();
    }

    @Transactional(readOnly = true)
    public LedgerViews.UsageBalanceView getCustomerUsageBalance(UUID userId) {
        var accOpt = accountRepository.findByOwnerUserIdAndCodeAndCurrency(userId, CODE_CUSTOMER_UNEARNED, CURRENCY_INR);
        if (accOpt.isEmpty()) {
            return new LedgerViews.UsageBalanceView(userId, CURRENCY_INR, 0L);
        }
        return new LedgerViews.UsageBalanceView(userId, CURRENCY_INR, getNetBalancePaise(accOpt.get().getId()));
    }

    @Transactional(readOnly = true)
    public List<LedgerViews.FinancialTransactionView> listUserTransactions(UUID userId, int page, int size) {
        List<FinancialAccountEntity> accounts = accountRepository.findByOwnerUserId(userId);
        if (accounts.isEmpty()) {
            return List.of();
        }
        Set<UUID> accountIds = accounts.stream().map(FinancialAccountEntity::getId).collect(Collectors.toSet());
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        return entryRepository.findByAccountIdInOrderByCreatedAtDescIdDesc(accountIds, pageable).stream()
                .map(e -> new LedgerViews.FinancialTransactionView(
                        e.getId(), e.getJournalId(), e.getAccountId(), e.getSide(),
                        e.getAmountPaise(), e.getCurrency(), e.getCreatedAt()))
                .toList();
    }

    private String computeRequestDigest(PostingRequest request, UUID reversalOf) {
        String linesStr = request.lines().stream()
                .map(l -> l.accountId() + ":" + l.side().name() + ":" + l.amountPaise())
                .collect(Collectors.joining(","));
        return dataProtector.hashSecret(
                request.businessType() + "|" + request.businessId() + "|" + reversalOf + "|"
                        + request.currency() + "|" + linesStr);
    }

    private static PostedJournalView toJournalView(JournalEntity journal, List<LedgerEntryEntity> entries) {
        return new PostedJournalView(
                journal.getId(),
                journal.getBusinessType(),
                journal.getBusinessId(),
                journal.getReversalOf(),
                journal.getCurrency(),
                journal.getPostedAt(),
                entries.stream().map(e -> new PostingLine(e.getAccountId(), e.getSide(), e.getAmountPaise())).toList());
    }
}
