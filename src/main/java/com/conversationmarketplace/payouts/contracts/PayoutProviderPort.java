package com.conversationmarketplace.payouts.contracts;

import java.util.UUID;

/** Provider SPI for verified beneficiary onboarding and idempotent payout disbursement transfers. */
public interface PayoutProviderPort {
    enum PayoutTransferStatus {
        PENDING,
        SUCCEEDED,
        FAILED,
        UNKNOWN
    }

    String providerName();

    boolean verifyWebhookSignature(String rawBody, String signatureHeader);

    BeneficiaryVerificationResult verifyBeneficiary(
            UUID listenerId,
            UUID beneficiaryId,
            String accountTypeHint,
            String destinationInput,
            String idempotencyKey);

    PayoutTransferResult initiateTransfer(
            UUID payoutId,
            String destinationToken,
            long amountPaise,
            String currency,
            String idempotencyKey);

    record BeneficiaryVerificationResult(
            String destinationToken,
            String maskedDestination,
            boolean identityVerified,
            boolean bankUpiVerified,
            boolean taxCheckVerified
    ) {
    }

    record PayoutTransferResult(
            PayoutTransferStatus status,
            String transferRef,
            String failureReason
    ) {
    }
}
