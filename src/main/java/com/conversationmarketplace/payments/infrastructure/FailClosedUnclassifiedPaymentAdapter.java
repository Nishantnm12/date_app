package com.conversationmarketplace.payments.infrastructure;

import com.conversationmarketplace.payments.contracts.PaymentProviderPort;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Default fail-closed payment adapter: no commercial payment-model implementation is active
 * prior to written FR-PAY-002 Play/RBI classification and approval.
 */
@Component
class FailClosedUnclassifiedPaymentAdapter implements PaymentProviderPort {
    @Override
    public String providerName() {
        return "unclassified";
    }

    @Override
    public boolean verifyWebhookSignature(String rawBody, String signatureHeader) {
        return false;
    }

    @Override
    public ProviderOrderResult createOrder(
            UUID userId, UUID paymentId, long amountPaise, String currency, String idempotencyKey) {
        throw new ApiProblemException(503, "PAYMENT_CLASSIFICATION_REQUIRED",
                "Commercial payment collection is disabled pending written FR-PAY-002 classification.");
    }

    @Override
    public ProviderRefundResult createRefund(
            UUID paymentId, String providerPaymentRef, UUID refundId,
            long amountPaise, String currency, String idempotencyKey) {
        throw new ApiProblemException(503, "PAYMENT_CLASSIFICATION_REQUIRED",
                "Commercial payment refunds are disabled pending written FR-PAY-002 classification.");
    }
}
