package com.conversationmarketplace.reconciliation.application;

import com.conversationmarketplace.ledger.contracts.LedgerContract;
import com.conversationmarketplace.payments.contracts.PaymentsQueryContract;
import com.conversationmarketplace.payouts.contracts.PayoutState;
import com.conversationmarketplace.payouts.contracts.PayoutsContract;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.EventOutbox;
import com.conversationmarketplace.platform.contracts.OutboxEvent;
import com.conversationmarketplace.reconciliation.domain.ReconciliationRules;
import com.conversationmarketplace.reconciliation.infrastructure.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class ReconciliationService {
    private final ReconciliationRunJpaRepository runRepository;
    private final ReconciliationItemJpaRepository itemRepository;
    private final PaymentsQueryContract paymentsQuery;
    private final PayoutsContract payoutsContract;
    private final LedgerContract ledgerContract;
    private final EventOutbox outbox;
    private final Clock clock = Clock.systemUTC();

    public ReconciliationService(
            ReconciliationRunJpaRepository runRepository,
            ReconciliationItemJpaRepository itemRepository,
            PaymentsQueryContract paymentsQuery,
            PayoutsContract payoutsContract,
            LedgerContract ledgerContract,
            EventOutbox outbox) {
        this.runRepository = runRepository;
        this.itemRepository = itemRepository;
        this.paymentsQuery = paymentsQuery;
        this.payoutsContract = payoutsContract;
        this.ledgerContract = ledgerContract;
        this.outbox = outbox;
    }

    @Transactional
    public ReconciliationViews.ReconciliationRunView runReconciliation(
            UUID actorId,
            String provider,
            Instant periodStart,
            Instant periodEnd,
            List<ReconciliationRules.StatementEntry> statementEntries) {
        if (provider == null || provider.isBlank()) {
            throw new ApiProblemException(400, "PROVIDER_REQUIRED", "Provider is required.");
        }
        if (periodStart == null || periodEnd == null || periodEnd.isBefore(periodStart)) {
            throw new ApiProblemException(400, "INVALID_PERIOD", "Valid reconciliation time range is required.");
        }
        String trimmedProvider = provider.trim();

        List<ReconciliationRules.InternalRecord> internals = new ArrayList<>();
        for (var p : paymentsQuery.listProviderPayments(trimmedProvider, periodStart, periodEnd)) {
            if ("CAPTURED".equals(p.state()) || "REFUNDED".equals(p.state())) {
                internals.add(new ReconciliationRules.InternalRecord(
                        ReconciliationRules.ItemType.PAYMENT, p.id(), p.providerPaymentRef(), p.amountPaise(), "CAPTURED"));
            }
        }
        for (var r : paymentsQuery.listProviderRefunds(trimmedProvider, periodStart, periodEnd)) {
            if ("SUCCEEDED".equals(r.state()) || "UNKNOWN".equals(r.state())) {
                internals.add(new ReconciliationRules.InternalRecord(
                        ReconciliationRules.ItemType.REFUND, r.id(), r.providerRefundRef(), r.amountPaise(), r.state()));
            }
        }
        for (var po : payoutsContract.listProviderPayouts(trimmedProvider, periodStart, periodEnd)) {
            if (po.state() == PayoutState.PAID || po.state() == PayoutState.UNKNOWN) {
                internals.add(new ReconciliationRules.InternalRecord(
                        ReconciliationRules.ItemType.PAYOUT, po.payoutId(), po.transferRef(), po.amountPaise(), po.state().name()));
            }
        }

        long imbalance = ledgerContract.totalLedgerImbalancePaise();
        List<ReconciliationRules.MatchedResult> matches = ReconciliationRules.reconcile(
                internals,
                statementEntries == null ? List.of() : statementEntries,
                imbalance);

        int discrepancies = (int) matches.stream()
                .filter(m -> m.status() != ReconciliationRules.ItemStatus.MATCHED)
                .count();
        String runStatus = discrepancies == 0
                ? ReconciliationRunEntity.STATUS_COMPLETED
                : ReconciliationRunEntity.STATUS_DISCREPANCIES_FOUND;

        Instant now = clock.instant();
        ReconciliationRunEntity run = runRepository.save(new ReconciliationRunEntity(
                UUID.randomUUID(), trimmedProvider, periodStart, periodEnd,
                runStatus, matches.size(), discrepancies, actorId, now));

        for (ReconciliationRules.MatchedResult m : matches) {
            itemRepository.save(new ReconciliationItemEntity(
                    UUID.randomUUID(), run.getId(), m.type(), m.providerRef(),
                    m.internalRefId(), m.expectedPaise(), m.observedPaise(), m.status(), now));
        }

        outbox.append(new OutboxEvent(
                UUID.randomUUID(), "reconciliation_run", run.getId(),
                "reconciliation.completed",
                "{\"provider\":\"" + trimmedProvider + "\",\"discrepancies\":" + discrepancies + "}",
                now));
        return toRunView(run);
    }

    @Transactional(readOnly = true)
    public List<ReconciliationViews.ReconciliationRunView> listRuns(int page, int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        return runRepository.findAllByOrderByCreatedAtDescIdDesc(pageable).stream()
                .map(ReconciliationService::toRunView)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ReconciliationViews.ReconciliationItemView> listRunItems(UUID runId) {
        if (!runRepository.existsById(runId)) {
            throw new ApiProblemException(404, "RECONCILIATION_RUN_NOT_FOUND", "Reconciliation run not found.");
        }
        return itemRepository.findByRunIdOrderByCreatedAtAscIdAsc(runId).stream()
                .map(ReconciliationService::toItemView)
                .toList();
    }

    @Transactional
    public ReconciliationViews.ReconciliationItemView resolveItem(
            UUID actorId, UUID itemId, String action, String reason) {
        if (action == null || action.isBlank() || reason == null || reason.isBlank()) {
            throw new ApiProblemException(400, "REASON_AND_ACTION_REQUIRED", "Resolution action and reason are required.");
        }
        ReconciliationItemEntity item = itemRepository.findByIdForUpdate(itemId)
                .orElseThrow(() -> new ApiProblemException(404, "RECONCILIATION_ITEM_NOT_FOUND", "Reconciliation item not found."));
        if (item.getStatus() == ReconciliationRules.ItemStatus.MATCHED
                || item.getStatus() == ReconciliationRules.ItemStatus.RESOLVED) {
            throw new ApiProblemException(409, "RECONCILIATION_ITEM_NOT_OPEN", "Reconciliation item does not require resolution.");
        }
        ReconciliationRunEntity run = runRepository.findByIdForUpdate(item.getRunId())
                .orElseThrow(() -> new IllegalStateException("Missing run " + item.getRunId()));

        Instant now = clock.instant();
        item.setStatus(ReconciliationRules.ItemStatus.RESOLVED);
        item.setResolutionAction(action.trim());
        item.setResolutionReason(reason.trim());
        item.setResolvedBy(actorId);
        item.setResolvedAt(now);
        itemRepository.save(item);

        int remainingOpen = Math.max(0, run.getDiscrepancyCount() - 1);
        run.setDiscrepancyCount(remainingOpen);
        if (remainingOpen == 0) {
            run.setStatus(ReconciliationRunEntity.STATUS_COMPLETED);
        }
        runRepository.save(run);

        return toItemView(item);
    }

    private static ReconciliationViews.ReconciliationRunView toRunView(ReconciliationRunEntity r) {
        return new ReconciliationViews.ReconciliationRunView(
                r.getId(), r.getProvider(), r.getPeriodStart(), r.getPeriodEnd(), r.getStatus(),
                r.getTotalItems(), r.getDiscrepancyCount(), r.getInitiatedBy(), r.getCreatedAt(), r.getCompletedAt());
    }

    private static ReconciliationViews.ReconciliationItemView toItemView(ReconciliationItemEntity i) {
        return new ReconciliationViews.ReconciliationItemView(
                i.getId(), i.getRunId(), i.getItemType(), i.getProviderRef(), i.getInternalRefId(),
                i.getExpectedPaise(), i.getObservedPaise(), i.getStatus(), i.getResolutionAction(),
                i.getResolutionReason(), i.getResolvedBy(), i.getResolvedAt(), i.getCreatedAt());
    }
}
