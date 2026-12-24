package com.conversationmarketplace.earnings.application;

import com.conversationmarketplace.calling.contracts.CallSessionState;
import com.conversationmarketplace.calling.contracts.CallingContract;
import com.conversationmarketplace.earnings.contracts.EarningState;
import com.conversationmarketplace.earnings.contracts.EarningsContract;
import com.conversationmarketplace.earnings.domain.EarningsCalculationRules;
import com.conversationmarketplace.earnings.infrastructure.*;
import com.conversationmarketplace.ledger.contracts.AccountType;
import com.conversationmarketplace.ledger.contracts.EntrySide;
import com.conversationmarketplace.ledger.contracts.LedgerContract;
import com.conversationmarketplace.payments.contracts.FundingPort;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class SettlementService implements EarningsContract {
    private final CallingContract callingContract;
    private final LedgerContract ledgerContract;
    private final FundingPort fundingPort;
    private final ListenerEarningJpaRepository earningRepository;
    private final EarningLifecycleEventJpaRepository lifecycleRepository;
    private final EarningAllocationJpaRepository allocationRepository;
    private final Clock clock = Clock.systemUTC();

    public SettlementService(
            CallingContract callingContract,
            LedgerContract ledgerContract,
            FundingPort fundingPort,
            ListenerEarningJpaRepository earningRepository,
            EarningLifecycleEventJpaRepository lifecycleRepository,
            EarningAllocationJpaRepository allocationRepository) {
        this.callingContract = callingContract;
        this.ledgerContract = ledgerContract;
        this.fundingPort = fundingPort;
        this.earningRepository = earningRepository;
        this.lifecycleRepository = lifecycleRepository;
        this.allocationRepository = allocationRepository;
    }

    @Override
    @Transactional
    public void settleSession(UUID sessionId) {
        Optional<LedgerContract.SessionSettlementView> existingSettlement = ledgerContract.findSessionSettlement(sessionId);
        if (existingSettlement.isPresent()) {
            callingContract.markSettled(sessionId);
            return;
        }

        CallingContract.SessionSettlementInput input = callingContract.findSessionForSettlement(sessionId)
                .orElseThrow(() -> new ApiProblemException(404, "SESSION_NOT_FOUND", "Session not found."));

        if (!isSettlableTerminalState(input.state())) {
            throw new ApiProblemException(409, "SESSION_NOT_ENDED", "Only ended sessions can be settled.");
        }

        long effectiveBillableMs = input.state() == CallSessionState.COMPLETED ? input.billableMs() : 0L;
        long chargePaise = 0L;
        if (input.state() == CallSessionState.COMPLETED && effectiveBillableMs > 0L && input.paisePerUnit() > 0L) {
            long fenceRemaining = fundingPort.maxAllowedChargePaise(sessionId);
            long cap = fenceRemaining > 0L
                    ? Math.min(input.authorizedLimitPaise(), fenceRemaining)
                    : input.authorizedLimitPaise();
            chargePaise = EarningsCalculationRules.computeBoundedChargePaise(
                    effectiveBillableMs,
                    input.paisePerUnit(),
                    input.unitMs(),
                    cap);
        }

        if (chargePaise <= 0L) {
            fundingPort.releaseReservation(sessionId);
            ledgerContract.recordSessionSettlement(
                    sessionId,
                    null,
                    effectiveBillableMs,
                    0L,
                    EarningsCalculationRules.CALCULATION_VERSION,
                    input.evidenceDigest());
            callingContract.markSettled(sessionId);
            return;
        }

        fundingPort.consumeAndRelease(sessionId, chargePaise);

        EarningsCalculationRules.Split split = EarningsCalculationRules.allocate(
                chargePaise,
                EarningsCalculationRules.DEFAULT_LISTENER_SHARE_BPS,
                EarningsCalculationRules.DEFAULT_TAX_BPS);

        UUID customerAccount = ledgerContract.getOrCreateUserAccount(
                input.customerId(),
                LedgerContract.CODE_CUSTOMER_UNEARNED,
                AccountType.LIABILITY,
                EntrySide.CREDIT);
        UUID debitAccount = ledgerContract.getNetBalancePaise(customerAccount) >= chargePaise
                ? customerAccount
                : ledgerContract.getSystemAccount(LedgerContract.CODE_PROVIDER_CLEARING);

        UUID listenerAccount = ledgerContract.getOrCreateUserAccount(
                input.listenerId(),
                LedgerContract.CODE_LISTENER_PAYABLE,
                AccountType.LIABILITY,
                EntrySide.CREDIT);
        UUID revenueAccount = ledgerContract.getSystemAccount(LedgerContract.CODE_PLATFORM_REVENUE);
        UUID taxAccount = ledgerContract.getSystemAccount(LedgerContract.CODE_TAX_PAYABLE);

        List<LedgerContract.PostingLine> lines = new ArrayList<>(4);
        lines.add(new LedgerContract.PostingLine(debitAccount, EntrySide.DEBIT, chargePaise));
        if (split.listenerPaise() > 0L) {
            lines.add(new LedgerContract.PostingLine(listenerAccount, EntrySide.CREDIT, split.listenerPaise()));
        }
        if (split.platformFeePaise() > 0L) {
            lines.add(new LedgerContract.PostingLine(revenueAccount, EntrySide.CREDIT, split.platformFeePaise()));
        }
        if (split.taxPaise() > 0L) {
            lines.add(new LedgerContract.PostingLine(taxAccount, EntrySide.CREDIT, split.taxPaise()));
        }

        LedgerContract.PostedJournalView journal = ledgerContract.postBalancedJournal(new LedgerContract.PostingRequest(
                "SESSION_SETTLEMENT",
                sessionId,
                "settlement:" + sessionId,
                input.currency(),
                "Session settlement " + sessionId,
                lines));

        LedgerContract.SessionSettlementView settlement = ledgerContract.recordSessionSettlement(
                sessionId,
                journal.journalId(),
                effectiveBillableMs,
                chargePaise,
                EarningsCalculationRules.CALCULATION_VERSION,
                input.evidenceDigest());

        Instant now = clock.instant();
        ListenerEarningEntity earning = earningRepository.save(new ListenerEarningEntity(
                UUID.randomUUID(),
                settlement.settlementId(),
                sessionId,
                input.listenerId(),
                journal.journalId(),
                split.grossPaise(),
                split.platformFeePaise(),
                split.taxPaise(),
                split.listenerPaise(),
                input.ratePolicyVersion(),
                EarningsCalculationRules.CALCULATION_VERSION,
                EarningState.PENDING,
                now));

        allocationRepository.save(new EarningAllocationEntity(earning.getId(), split.listenerPaise(), now));
        lifecycleRepository.save(new EarningLifecycleEventEntity(
                UUID.randomUUID(),
                earning.getId(),
                EarningState.PENDING,
                split.listenerPaise(),
                "settlement:" + sessionId,
                now));

        callingContract.markSettled(sessionId);
    }

    @Override
    @Transactional(readOnly = true)
    public EarningsSummaryView getEarningsSummary(UUID listenerId) {
        long grossNetEarnings = earningRepository.findByListenerId(listenerId).stream()
                .mapToLong(ListenerEarningEntity::getNetEarningPaise)
                .reduce(0L, Math::addExact);

        List<Object[]> sums = allocationRepository.sumAllocationsForListener(listenerId);
        if (sums.isEmpty()) {
            return new EarningsSummaryView(listenerId, grossNetEarnings, 0L, 0L, 0L, 0L, 0L, 0L, 0L);
        }
        Object[] row = sums.getFirst();
        return new EarningsSummaryView(
                listenerId,
                grossNetEarnings,
                0L,
                ((Number) row[0]).longValue(),
                ((Number) row[1]).longValue(),
                ((Number) row[2]).longValue(),
                ((Number) row[3]).longValue(),
                ((Number) row[4]).longValue(),
                ((Number) row[5]).longValue());
    }

    @Override
    @Transactional
    public void releasePendingToAvailable(UUID earningId, String sourceRef) {
        ListenerEarningEntity earning = earningRepository.findByIdForUpdate(earningId)
                .orElseThrow(() -> new ApiProblemException(404, "EARNING_NOT_FOUND", "Listener earning record not found."));
        EarningAllocationEntity alloc = allocationRepository.findByIdForUpdate(earningId)
                .orElseThrow(() -> new IllegalStateException("Missing earning allocation for " + earningId));

        if (alloc.getPendingPaise() == 0L) {
            if (earning.getState() == EarningState.AVAILABLE) {
                return;
            }
            throw new ApiProblemException(409, "EARNING_NOT_PENDING", "No pending balance available to release.");
        }

        long amount = alloc.getPendingPaise();
        Instant now = clock.instant();
        alloc.setPendingPaise(0L);
        alloc.setAvailablePaise(Math.addExact(alloc.getAvailablePaise(), amount));
        alloc.setUpdatedAt(now);
        allocationRepository.save(alloc);

        earning.setState(EarningState.AVAILABLE);
        earning.setUpdatedAt(now);
        earningRepository.save(earning);

        lifecycleRepository.save(new EarningLifecycleEventEntity(
                UUID.randomUUID(),
                earningId,
                EarningState.AVAILABLE,
                amount,
                (sourceRef == null || sourceRef.isBlank()) ? "release:" + earningId : sourceRef,
                now));
    }

    @Override
    @Transactional
    public List<EarningAllocationSlice> reserveAvailableForPayout(UUID listenerId, long amountPaise, String sourceRef) {
        if (amountPaise <= 0L) {
            throw new ApiProblemException(422, "INVALID_PAYOUT_AMOUNT", "Payout amount must be positive.");
        }
        List<ListenerEarningEntity> earnings = earningRepository.findByListenerIdOrderByIdAscForUpdate(listenerId);
        List<EarningAllocationEntity> allocs = new ArrayList<>(earnings.size());
        long totalAvailable = 0L;
        for (ListenerEarningEntity earning : earnings) {
            EarningAllocationEntity alloc = allocationRepository.findByIdForUpdate(earning.getId())
                    .orElseThrow(() -> new IllegalStateException("Missing earning allocation for " + earning.getId()));
            allocs.add(alloc);
            totalAvailable = Math.addExact(totalAvailable, alloc.getAvailablePaise());
        }
        if (totalAvailable < amountPaise) {
            throw new ApiProblemException(409, "INSUFFICIENT_AVAILABLE_EARNINGS",
                    "Requested payout exceeds available verified earnings.");
        }

        long remaining = amountPaise;
        Instant now = clock.instant();
        List<EarningAllocationSlice> slices = new ArrayList<>();
        for (int i = 0; i < earnings.size() && remaining > 0L; i++) {
            ListenerEarningEntity earning = earnings.get(i);
            EarningAllocationEntity alloc = allocs.get(i);
            long available = alloc.getAvailablePaise();
            if (available <= 0L) {
                continue;
            }
            long take = Math.min(remaining, available);
            alloc.setAvailablePaise(available - take);
            alloc.setPayoutRequestedPaise(Math.addExact(alloc.getPayoutRequestedPaise(), take));
            alloc.setUpdatedAt(now);
            allocationRepository.save(alloc);

            if (alloc.getAvailablePaise() == 0L && alloc.getPendingPaise() == 0L && alloc.getHeldPaise() == 0L) {
                earning.setState(EarningState.PAYOUT_REQUESTED);
            }
            earning.setUpdatedAt(now);
            earningRepository.save(earning);

            lifecycleRepository.save(new EarningLifecycleEventEntity(
                    UUID.randomUUID(),
                    earning.getId(),
                    EarningState.PAYOUT_REQUESTED,
                    take,
                    sourceRef,
                    now));
            slices.add(new EarningAllocationSlice(earning.getId(), take));
            remaining -= take;
        }
        return slices;
    }

    @Override
    @Transactional
    public void markPayoutPaid(List<EarningAllocationSlice> slices, String sourceRef) {
        Instant now = clock.instant();
        for (EarningAllocationSlice slice : slices) {
            ListenerEarningEntity earning = earningRepository.findByIdForUpdate(slice.earningId())
                    .orElseThrow(() -> new IllegalStateException("Missing earning " + slice.earningId()));
            EarningAllocationEntity alloc = allocationRepository.findByIdForUpdate(slice.earningId())
                    .orElseThrow(() -> new IllegalStateException("Missing allocation " + slice.earningId()));
            if (alloc.getPayoutRequestedPaise() < slice.amountPaise()) {
                throw new IllegalStateException("Reserved payout allocation underflow for earning " + slice.earningId());
            }
            alloc.setPayoutRequestedPaise(alloc.getPayoutRequestedPaise() - slice.amountPaise());
            alloc.setPaidPaise(Math.addExact(alloc.getPaidPaise(), slice.amountPaise()));
            alloc.setUpdatedAt(now);
            allocationRepository.save(alloc);

            if (alloc.getPayoutRequestedPaise() == 0L && alloc.getAvailablePaise() == 0L
                    && alloc.getPendingPaise() == 0L && alloc.getHeldPaise() == 0L) {
                earning.setState(EarningState.PAID);
            }
            earning.setUpdatedAt(now);
            earningRepository.save(earning);

            lifecycleRepository.save(new EarningLifecycleEventEntity(
                    UUID.randomUUID(), earning.getId(), EarningState.PAID, slice.amountPaise(), sourceRef, now));
        }
    }

    @Override
    @Transactional
    public void releasePayoutAllocation(List<EarningAllocationSlice> slices, String sourceRef) {
        Instant now = clock.instant();
        for (EarningAllocationSlice slice : slices) {
            ListenerEarningEntity earning = earningRepository.findByIdForUpdate(slice.earningId())
                    .orElseThrow(() -> new IllegalStateException("Missing earning " + slice.earningId()));
            EarningAllocationEntity alloc = allocationRepository.findByIdForUpdate(slice.earningId())
                    .orElseThrow(() -> new IllegalStateException("Missing allocation " + slice.earningId()));
            if (alloc.getPayoutRequestedPaise() < slice.amountPaise()) {
                throw new IllegalStateException("Reserved payout allocation underflow for earning " + slice.earningId());
            }
            alloc.setPayoutRequestedPaise(alloc.getPayoutRequestedPaise() - slice.amountPaise());
            alloc.setAvailablePaise(Math.addExact(alloc.getAvailablePaise(), slice.amountPaise()));
            alloc.setUpdatedAt(now);
            allocationRepository.save(alloc);

            if (alloc.getAvailablePaise() > 0L) {
                earning.setState(EarningState.AVAILABLE);
            }
            earning.setUpdatedAt(now);
            earningRepository.save(earning);

            lifecycleRepository.save(new EarningLifecycleEventEntity(
                    UUID.randomUUID(), earning.getId(), EarningState.AVAILABLE, slice.amountPaise(), sourceRef, now));
        }
    }

    @Transactional(readOnly = true)
    public List<EarningsViews.EarningView> listListenerEarnings(UUID listenerId, int page, int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        return earningRepository.findByListenerIdOrderByCreatedAtDescIdDesc(listenerId, pageable).stream()
                .map(e -> new EarningsViews.EarningView(
                        e.getId(),
                        e.getSettlementId(),
                        e.getSessionId(),
                        e.getListenerId(),
                        e.getJournalId(),
                        e.getGrossPaise(),
                        e.getPlatformFeePaise(),
                        e.getTaxPaise(),
                        e.getNetEarningPaise(),
                        e.getRatePolicyVersion(),
                        e.getCalculationVersion(),
                        e.getState(),
                        e.getCreatedAt(),
                        e.getUpdatedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public EarningsViews.SessionReceiptView getSessionReceipt(UUID callerId, UUID sessionId) {
        CallingContract.SessionSettlementInput input = callingContract.findSessionForSettlement(sessionId)
                .orElseThrow(() -> new ApiProblemException(404, "SESSION_NOT_FOUND", "Session not found."));
        if (!input.customerId().equals(callerId) && !input.listenerId().equals(callerId)) {
            throw new ApiProblemException(403, "FORBIDDEN", "Only session participants can access this receipt.");
        }
        LedgerContract.SessionSettlementView settlement = ledgerContract.findSessionSettlement(sessionId)
                .orElseThrow(() -> new ApiProblemException(409, "SETTLEMENT_PENDING", "Session settlement is not available yet."));

        return new EarningsViews.SessionReceiptView(
                sessionId,
                settlement.settlementId(),
                settlement.journalId(),
                input.state(),
                settlement.billableMs(),
                settlement.chargePaise(),
                input.paisePerUnit(),
                input.unitMs(),
                input.authorizedLimitPaise(),
                input.currency(),
                input.ratePolicyVersion(),
                settlement.calculationVersion(),
                settlement.evidenceDigest());
    }

    private static boolean isSettlableTerminalState(CallSessionState state) {
        return switch (state) {
            case COMPLETED, EXPIRED, CANCELLED, FAILED, SETTLED -> true;
            default -> false;
        };
    }
}
