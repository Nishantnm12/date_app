package com.conversationmarketplace.training.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TrainingModuleJpaRepository extends JpaRepository<TrainingModuleEntity, UUID> {
    List<TrainingModuleEntity> findByActiveTrueOrderByCodeAscVersionAsc();

    List<TrainingModuleEntity> findByCodeAndActiveTrue(String code);

    Optional<TrainingModuleEntity> findByCodeAndVersion(String code, String version);
}
