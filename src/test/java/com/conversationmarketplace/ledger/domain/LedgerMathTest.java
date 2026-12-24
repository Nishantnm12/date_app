package com.conversationmarketplace.ledger.domain;

import com.conversationmarketplace.ledger.contracts.EntrySide;
import com.conversationmarketplace.ledger.contracts.LedgerContract.PostingLine;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class LedgerMathTest {
    @Test
    void rejectsUnbalancedNonPositiveSingleLineAndIntegerOverflow() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();

        assertThatCode(() -> LedgerMath.validateBalancedLines(List.of(
                new PostingLine(a, EntrySide.DEBIT, 500L),
                new PostingLine(b, EntrySide.CREDIT, 500L)))).doesNotThrowAnyException();

        assertThatThrownBy(() -> LedgerMath.validateBalancedLines(List.of(
                new PostingLine(a, EntrySide.DEBIT, 500L))))
                .hasMessage("JOURNAL_REQUIRES_AT_LEAST_TWO_LINES");

        assertThatThrownBy(() -> LedgerMath.validateBalancedLines(List.of(
                new PostingLine(a, EntrySide.DEBIT, 500L),
                new PostingLine(b, EntrySide.CREDIT, 499L))))
                .hasMessage("UNBALANCED_JOURNAL");

        assertThatThrownBy(() -> LedgerMath.validateBalancedLines(List.of(
                new PostingLine(a, EntrySide.DEBIT, 0L),
                new PostingLine(b, EntrySide.CREDIT, 0L))))
                .hasMessage("NON_POSITIVE_LEDGER_AMOUNT");

        assertThatThrownBy(() -> LedgerMath.validateBalancedLines(List.of(
                new PostingLine(a, EntrySide.DEBIT, Long.MAX_VALUE),
                new PostingLine(a, EntrySide.DEBIT, 1L),
                new PostingLine(b, EntrySide.CREDIT, Long.MAX_VALUE))))
                .isInstanceOf(ArithmeticException.class);
    }

    @ParameterizedTest
    @ValueSource(longs = {0L, 1L, 33L, 100L, 999L, 123_456L})
    void splitAllocationAlwaysConservesTotalChargePaise(long chargePaise) {
        var split = LedgerMath.allocateChargeConserving(chargePaise, 7000, 1800);
        assertThat(split.listenerPaise()).isNotNegative();
        assertThat(split.platformPaise()).isNotNegative();
        assertThat(split.taxPaise()).isNotNegative();
        assertThat(split.listenerPaise() + split.platformPaise() + split.taxPaise()).isEqualTo(chargePaise);
    }
}
