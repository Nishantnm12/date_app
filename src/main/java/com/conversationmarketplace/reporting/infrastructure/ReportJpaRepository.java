package com.conversationmarketplace.reporting.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReportJpaRepository extends JpaRepository<ReportEntity, UUID> {
    List<ReportEntity> findByReporterIdOrderByCreatedAtDesc(UUID reporterId);

    Optional<ReportEntity> findByIdAndReporterId(UUID id, UUID reporterId);
}
