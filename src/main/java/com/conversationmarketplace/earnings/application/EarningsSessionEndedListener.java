package com.conversationmarketplace.earnings.application;

import com.conversationmarketplace.calling.contracts.SessionEndedEvent;
import com.conversationmarketplace.earnings.contracts.EarningsContract;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class EarningsSessionEndedListener {
    private final EarningsContract earningsContract;

    public EarningsSessionEndedListener(EarningsContract earningsContract) {
        this.earningsContract = earningsContract;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onSessionEnded(SessionEndedEvent event) {
        earningsContract.settleSession(event.sessionId());
    }
}
