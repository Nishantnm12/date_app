package com.conversationmarketplace.identity.infrastructure;

import com.conversationmarketplace.identity.contracts.OtpPurpose;
import com.conversationmarketplace.identity.contracts.SmsSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Non-production local/test SMS sink; never logs OTP codes or phone numbers. */
@Component
@Profile("!prod")
class LocalSmsSender implements SmsSender {
    private static final Logger LOG = LoggerFactory.getLogger(LocalSmsSender.class);

    @Override
    public void sendOtp(String normalizedE164Phone, String code, OtpPurpose purpose) {
        LOG.info("Non-production SMS sink invoked for purpose={}", purpose);
    }
}
