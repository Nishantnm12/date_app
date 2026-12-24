package com.conversationmarketplace.payments.contracts;

import java.util.UUID;

/** Model-neutral payment provider SPI; no selected commercial payment adapter is wired before classification. */
public interface PaymentProviderPort {
    enum RefundProviderStatus {
        SUCCEEDED,
        FAILED,
        UNKNOWN
    }

    String providerName();

    boolean verifyWebhookSignature(String rawBody, String signatureHeader);

    ProviderOrderResult createOrder(UUID userId, UUID paymentId, long amountPaise, String currency, String idempotencyKey);

    default ProviderRefundResult createRefund(
            UUID paymentId,
            String providerPaymentRef,
            UUID refundId,
            long amountPaise,
            String currency,
            String idempotencyKey) {
        return new ProviderRefundResult(RefundProviderStatus.UNKNOWN, "refund_pending_" + refundId);
    }

    record ProviderOrderResult(String providerPaymentRef) {
    }

    record ProviderRefundResult(RefundProviderStatus status, String providerRefundRef) {
    }
}
