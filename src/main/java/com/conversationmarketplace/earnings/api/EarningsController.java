package com.conversationmarketplace.earnings.api;

import com.conversationmarketplace.earnings.application.EarningsViews;
import com.conversationmarketplace.earnings.application.SettlementService;
import com.conversationmarketplace.earnings.contracts.EarningsContract;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.platform.contracts.SecurityPrincipalAccessor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class EarningsController {
    private final SettlementService settlementService;
    private final SecurityPrincipalAccessor principalAccessor;

    public EarningsController(SettlementService settlementService, SecurityPrincipalAccessor principalAccessor) {
        this.settlementService = settlementService;
        this.principalAccessor = principalAccessor;
    }

    @GetMapping("/me/listener-earnings")
    public List<EarningsViews.EarningView> listMyEarnings(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return settlementService.listListenerEarnings(requirePrincipal().userId(), page, size);
    }

    @GetMapping("/me/listener-earnings/summary")
    public EarningsContract.EarningsSummaryView getMyEarningsSummary() {
        return settlementService.getEarningsSummary(requirePrincipal().userId());
    }

    @GetMapping("/sessions/{id}/receipt")
    public EarningsViews.SessionReceiptView getSessionReceipt(@PathVariable("id") UUID sessionId) {
        return settlementService.getSessionReceipt(requirePrincipal().userId(), sessionId);
    }

    private AuthenticatedPrincipal requirePrincipal() {
        return principalAccessor.currentPrincipal()
                .orElseThrow(() -> new ApiProblemException(401, "UNAUTHORIZED", "Authentication required."));
    }
}
