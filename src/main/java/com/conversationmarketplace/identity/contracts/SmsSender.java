package com.conversationmarketplace.identity.contracts;

/** Replaceable SMS delivery port for OTP challenges. */
public interface SmsSender {
    void sendOtp(String normalizedE164Phone, String code, OtpPurpose purpose);
}
