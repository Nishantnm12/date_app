package com.conversationmarketplace.ledger.api;

import com.conversationmarketplace.ledger.application.LedgerService;
import com.conversationmarketplace.ledger.application.LedgerViews;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.platform.contracts.SecurityPrincipalAccessor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/me")
public class LedgerController {
    private final LedgerService ledgerService;
    private final SecurityPrincipalAccessor principalAccessor;

    public LedgerController(LedgerService ledgerService, SecurityPrincipalAccessor principalAccessor) {
        this.ledgerService = ledgerService;
        this.principalAccessor = principalAccessor;
    }

    @GetMapping("/usage-balance")
    public LedgerViews.UsageBalanceView usageBalance() {
        return ledgerService.getCustomerUsageBalance(requireEligiblePrincipal().userId());
    }

    @GetMapping("/financial-transactions")
    public List<LedgerViews.FinancialTransactionView> financialTransactions(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ledgerService.listUserTransactions(requireEligiblePrincipal().userId(), page, size);
    }

    private AuthenticatedPrincipal requireEligiblePrincipal() {
        AuthenticatedPrincipal principal = principalAccessor.requirePrincipal();
        if (AuthenticatedPrincipal.SCOPE_ONBOARDING.equals(principal.scope())) {
            throw new ApiProblemException(403, "ONBOARDING_INCOMPLETE", "Marketplace eligibility is required.");
        }
        return principal;
    }
}
