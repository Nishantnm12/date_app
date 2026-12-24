package com.conversationmarketplace.payments.contracts;

import java.time.Instant;

/** Compliance gate enforcing FR-PAY-002 written classification before commercial payment operations. */
public interface PaymentComplianceGate {
    String SCOPE_PAYMENT_COLLECTION = "PAYMENT_COLLECTION";
    String SCOPE_PAYOUT_DISBURSEMENT = "PAYOUT_DISBURSEMENT";
    String SCOPE_SPENDABLE_CREDIT = "SPENDABLE_CREDIT";

    boolean isScopeApproved(String scope, Instant at);

    void requireScopeApproved(String scope, Instant at);
}
