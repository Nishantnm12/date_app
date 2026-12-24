package com.conversationmarketplace.payments.contracts;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Read-only query contract exposing payments and refunds for financial reconciliation. */
public interface PaymentsQueryContract {
    record ReconciliationPaymentView(
            UUID id,
            String provider,
            String providerPaymentRef,
            long amountPaise,
            String currency,
            String state,
            Instant createdAt
    ) {
    }

    record ReconciliationRefundView(
            UUID id,
            UUID paymentId,
            String provider,
            String providerRefundRef,
            long amountPaise,
            String currency,
            String state,
            Instant createdAt
    ) {
    }

    List<ReconciliationPaymentView> listProviderPayments(String provider, Instant from, Instant to);

    List<ReconciliationRefundView> listProviderRefunds(String provider, Instant from, Instant to);
}
