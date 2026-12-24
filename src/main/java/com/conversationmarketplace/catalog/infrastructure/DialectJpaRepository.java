package com.conversationmarketplace.catalog.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DialectJpaRepository extends JpaRepository<DialectEntity, UUID> {
    List<DialectEntity> findByActiveTrueOrderByCodeAsc();

    List<DialectEntity> findByLanguageIdAndActiveTrueOrderByCodeAsc(UUID languageId);
}
