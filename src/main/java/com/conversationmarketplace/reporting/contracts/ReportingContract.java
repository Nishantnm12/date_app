package com.conversationmarketplace.reporting.contracts;

import java.util.Set;
import java.util.UUID;

/** Cross-module contract for bilateral block enforcement and participation projection updates. */
public interface ReportingContract {
    boolean isBlockedBetween(UUID userA, UUID userB);

    Set<UUID> findBlockedPartnerIds(UUID userId);

    void recordSessionParticipant(UUID sessionId, UUID userId, String role);
}
