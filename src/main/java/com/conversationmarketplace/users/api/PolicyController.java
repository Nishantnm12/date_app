package com.conversationmarketplace.users.api;

import com.conversationmarketplace.users.application.UserAccountService;
import com.conversationmarketplace.users.application.UserViews;
import com.conversationmarketplace.users.contracts.PolicyKind;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/policies")
public class PolicyController {
    private final UserAccountService userAccountService;

    public PolicyController(UserAccountService userAccountService) {
        this.userAccountService = userAccountService;
    }

    @GetMapping
    public List<UserViews.PolicyView> listActive() {
        return userAccountService.listActivePolicies();
    }

    @GetMapping("/{kind}/{version}")
    public UserViews.PolicyView getPolicy(@PathVariable PolicyKind kind, @PathVariable String version) {
        return userAccountService.getPolicy(kind, version);
    }
}
