package com.conversationmarketplace.users.contracts;

public enum AdultStatus {
    UNKNOWN,
    ATTESTED,
    VERIFIED,
    REJECTED;

    public boolean isAdultEligible() {
        return this == ATTESTED || this == VERIFIED;
    }
}
