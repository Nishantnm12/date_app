package com.conversationmarketplace.payouts.infrastructure;

import com.conversationmarketplace.payouts.contracts.PayoutProviderPort;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Default fail-closed payout provider until FR-PAY-002 disbursement approval and adapter config exist. */
@Component
class FailClosedUnclassifiedPayoutAdapter implements PayoutProviderPort {
    @Override
    public String providerName() {
        return "unclassified";
    }

    @Override
    public boolean verifyWebhookSignature(String rawBody, String signatureHeader) {
        return false;
    }

    @Override
    public BeneficiaryVerificationResult verifyBeneficiary(
            UUID listenerId, UUID beneficiaryId, String accountTypeHint, String destinationInput, String idempotencyKey) {
        throw new ApiProblemException(503, "PAYMENT_CLASSIFICATION_REQUIRED",
                "Beneficiary payout verification is disabled pending written FR-PAY-002 approval.");
    }

    @Override
    public PayoutTransferResult initiateTransfer(
            UUID payoutId, String destinationToken, long amountPaise, String currency, String idempotencyKey) {
        throw new ApiProblemException(503, "PAYMENT_CLASSIFICATION_REQUIRED",
                "Commercial payout disbursement is disabled pending written FR-PAY-002 approval.");
    }
}
