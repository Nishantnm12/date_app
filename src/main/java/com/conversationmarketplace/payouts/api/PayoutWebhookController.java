package com.conversationmarketplace.payouts.api;

import com.conversationmarketplace.payouts.application.PayoutService;
import com.conversationmarketplace.payouts.application.PayoutViews;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/webhooks/payouts")
public class PayoutWebhookController {
    private final PayoutService payoutService;

    public PayoutWebhookController(PayoutService payoutService) {
        this.payoutService = payoutService;
    }

    @PostMapping("/{provider}")
    public PayoutViews.PayoutWebhookAckView handleWebhook(
            @PathVariable String provider,
            @RequestHeader(value = "X-Payout-Signature", required = false) String signature,
            @RequestBody String rawBody) {
        return payoutService.processWebhook(provider, signature, rawBody);
    }
}
