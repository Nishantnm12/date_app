package com.conversationmarketplace.rtc.api;

import com.conversationmarketplace.rtc.application.RtcService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/webhooks/rtc")
public class RtcWebhookController {
    private final RtcService rtcService;

    public RtcWebhookController(RtcService rtcService) {
        this.rtcService = rtcService;
    }

    @PostMapping("/{provider}")
    public RtcService.WebhookAck webhook(
            @PathVariable String provider,
            @RequestHeader(value = "X-Rtc-Signature", required = false) String signature,
            @RequestBody String rawBody) {
        return rtcService.processWebhook(provider, signature, rawBody);
    }
}
