package com.conversationmarketplace.users.infrastructure;

import com.conversationmarketplace.users.contracts.PolicyKind;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PolicyVersionJpaRepository extends JpaRepository<PolicyVersionEntity, UUID> {
    List<PolicyVersionEntity> findByActiveTrueOrderByKindAscVersionAsc();

    Optional<PolicyVersionEntity> findByKindAndVersion(PolicyKind kind, String version);
}
