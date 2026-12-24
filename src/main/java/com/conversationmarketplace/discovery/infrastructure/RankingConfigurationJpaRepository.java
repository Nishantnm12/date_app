package com.conversationmarketplace.discovery.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RankingConfigurationJpaRepository extends JpaRepository<RankingConfigurationEntity, UUID> {
    Optional<RankingConfigurationEntity> findTopByActiveTrueOrderByEffectiveAtDesc();

    Optional<RankingConfigurationEntity> findByVersion(String version);

    List<RankingConfigurationEntity> findByActiveTrue();
}
