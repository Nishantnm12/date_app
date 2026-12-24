package com.conversationmarketplace.listenerprofiles.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RateConfigurationJpaRepository extends JpaRepository<RateConfigurationEntity, UUID> {
    List<RateConfigurationEntity> findByListenerIdOrderByEffectiveFromDesc(UUID listenerId);

    @Query("select r from RateConfigurationEntity r where r.listenerId = :listenerId "
            + "and r.effectiveFrom <= :at and (r.effectiveTo is null or r.effectiveTo > :at) "
            + "order by r.effectiveFrom desc")
    List<RateConfigurationEntity> findEffectiveAt(UUID listenerId, Instant at);

    Optional<RateConfigurationEntity> findTopByListenerIdAndEffectiveToIsNullOrderByEffectiveFromDesc(UUID listenerId);
}
