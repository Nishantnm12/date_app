package com.conversationmarketplace.ledger.domain;

import com.conversationmarketplace.ledger.contracts.EntrySide;
import com.conversationmarketplace.ledger.contracts.LedgerContract;

import java.util.List;

/** Pure integer-paise arithmetic, balanced-journal validation, and deterministic split conservation. */
public final class LedgerMath {
    private LedgerMath() {
    }

    public record SplitAllocation(long listenerPaise, long platformPaise, long taxPaise) {
    }

    public static void validateBalancedLines(List<LedgerContract.PostingLine> lines) {
        if (lines == null || lines.size() < 2) {
            throw new IllegalArgumentException("JOURNAL_REQUIRES_AT_LEAST_TWO_LINES");
        }
        long debitSum = 0L;
        long creditSum = 0L;
        for (LedgerContract.PostingLine line : lines) {
            if (line.amountPaise() <= 0L) {
                throw new IllegalArgumentException("NON_POSITIVE_LEDGER_AMOUNT");
            }
            if (line.side() == EntrySide.DEBIT) {
                debitSum = Math.addExact(debitSum, line.amountPaise());
            } else if (line.side() == EntrySide.CREDIT) {
                creditSum = Math.addExact(creditSum, line.amountPaise());
            } else {
                throw new IllegalArgumentException("INVALID_ENTRY_SIDE");
            }
        }
        if (debitSum != creditSum) {
            throw new IllegalArgumentException("UNBALANCED_JOURNAL");
        }
    }

    /**
     * Computes exact integer-paise split conserving chargePaise = listener + platform + tax.
     * Any rounding remainder goes deterministically to platform revenue so total always equals chargePaise.
     */
    public static SplitAllocation allocateChargeConserving(long chargePaise, int listenerShareBps, int taxBps) {
        if (chargePaise < 0L || listenerShareBps < 0 || taxBps < 0 || listenerShareBps + taxBps > 10_000) {
            throw new IllegalArgumentException("INVALID_SPLIT_CONFIGURATION");
        }
        if (chargePaise == 0L) {
            return new SplitAllocation(0L, 0L, 0L);
        }
        long listenerPaise = Math.multiplyExact(chargePaise, listenerShareBps) / 10_000L;
        long taxPaise = Math.multiplyExact(chargePaise, taxBps) / 10_000L;
        long platformPaise = Math.subtractExact(chargePaise, Math.addExact(listenerPaise, taxPaise));
        return new SplitAllocation(listenerPaise, platformPaise, taxPaise);
    }

    public static long netBalance(EntrySide normalSide, long debitTotalPaise, long creditTotalPaise) {
        return normalSide == EntrySide.DEBIT
                ? Math.subtractExact(debitTotalPaise, creditTotalPaise)
                : Math.subtractExact(creditTotalPaise, debitTotalPaise);
    }
}
