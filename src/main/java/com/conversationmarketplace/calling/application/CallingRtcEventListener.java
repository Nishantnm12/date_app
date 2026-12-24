package com.conversationmarketplace.calling.application;

import com.conversationmarketplace.rtc.contracts.RtcNormalizedConnectionEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Routes verified normalized RTC connection events into the calling session aggregate. */
@Component
class CallingRtcEventListener {
    private final CallingService callingService;

    CallingRtcEventListener(CallingService callingService) {
        this.callingService = callingService;
    }

    @EventListener
    public void onRtcConnectionEvent(RtcNormalizedConnectionEvent event) {
        callingService.handleRtcConnectionEvent(event);
    }
}
