package com.conversationmarketplace.reporting.application;

import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.EventOutbox;
import com.conversationmarketplace.platform.contracts.OutboxEvent;
import com.conversationmarketplace.reporting.contracts.ReportingContract;
import com.conversationmarketplace.reporting.domain.ReportingRules;
import com.conversationmarketplace.reporting.infrastructure.*;
import com.conversationmarketplace.users.contracts.UserAccountContract;
import com.conversationmarketplace.users.contracts.UserSnapshot;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class ReportingService implements ReportingContract {
    private final ReportCategoryJpaRepository categoryRepository;
    private final ReportJpaRepository reportRepository;
    private final BlockJpaRepository blockRepository;
    private final BlockEventJpaRepository blockEventRepository;
    private final ReportingSessionParticipantJpaRepository participantRepository;
    private final UserAccountContract userAccountContract;
    private final EventOutbox outbox;
    private final Clock clock = Clock.systemUTC();

    public ReportingService(
            ReportCategoryJpaRepository categoryRepository,
            ReportJpaRepository reportRepository,
            BlockJpaRepository blockRepository,
            BlockEventJpaRepository blockEventRepository,
            ReportingSessionParticipantJpaRepository participantRepository,
            UserAccountContract userAccountContract,
            EventOutbox outbox) {
        this.categoryRepository = categoryRepository;
        this.reportRepository = reportRepository;
        this.blockRepository = blockRepository;
        this.blockEventRepository = blockEventRepository;
        this.participantRepository = participantRepository;
        this.userAccountContract = userAccountContract;
        this.outbox = outbox;
    }

    @Transactional(readOnly = true)
    public List<ReportingViews.ReportCategoryView> listCategories() {
        return categoryRepository.findByActiveTrueOrderByCodeAsc().stream()
                .map(c -> new ReportingViews.ReportCategoryView(c.getId(), c.getCode(), c.getLabel(), c.getDefaultSeverity()))
                .toList();
    }

    @Transactional
    public ReportingViews.ReportView createReport(
            UUID reporterId,
            UUID subjectUserId,
            UUID sessionId,
            UUID categoryId,
            String description) {
        requireActiveUser(reporterId);
        try {
            ReportingRules.validateDistinctParticipants(reporterId, subjectUserId, "SELF_REPORT_FORBIDDEN");
        } catch (IllegalArgumentException ex) {
            throw new ApiProblemException(422, ex.getMessage(), "Cannot report your own account.");
        }
        userAccountContract.findById(subjectUserId)
                .orElseThrow(() -> new ApiProblemException(404, "USER_NOT_FOUND", "Reported user not found."));
        if (sessionId != null) {
            boolean reporterInSession = participantRepository.existsByIdSessionIdAndIdUserId(sessionId, reporterId);
            boolean subjectInSession = participantRepository.existsByIdSessionIdAndIdUserId(sessionId, subjectUserId);
            if (!reporterInSession || !subjectInSession) {
                throw new ApiProblemException(403, "SESSION_PARTICIPATION_REQUIRED", "Report session does not match participants.");
            }
        }
        ReportCategoryEntity category = categoryRepository.findById(categoryId)
                .filter(ReportCategoryEntity::isActive)
                .orElseThrow(() -> new ApiProblemException(422, "INVALID_REPORT_CATEGORY", "Report category is not active."));
        String cleanDesc;
        try {
            cleanDesc = ReportingRules.validateDescription(description);
        } catch (IllegalArgumentException ex) {
            throw new ApiProblemException(422, ex.getMessage(), "Report description must be 10 to 2000 characters.");
        }
        Instant now = clock.instant();
        ReportEntity saved = reportRepository.save(new ReportEntity(
                UUID.randomUUID(),
                reporterId,
                subjectUserId,
                sessionId,
                category.getId(),
                category.getDefaultSeverity(),
                cleanDesc,
                now));
        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "report",
                saved.getId(),
                "reporting.report_created",
                "{\"severity\":\"" + saved.getSeverity() + "\"}",
                now));
        return toReportView(saved);
    }

    @Transactional(readOnly = true)
    public List<ReportingViews.ReportView> listMyReports(UUID reporterId) {
        return reportRepository.findByReporterIdOrderByCreatedAtDesc(reporterId).stream()
                .map(this::toReportView)
                .toList();
    }

    @Transactional(readOnly = true)
    public ReportingViews.ReportView getMyReport(UUID reporterId, UUID reportId) {
        ReportEntity report = reportRepository.findByIdAndReporterId(reportId, reporterId)
                .orElseThrow(() -> new ApiProblemException(404, "REPORT_NOT_FOUND", "Report not found."));
        return toReportView(report);
    }

    @Transactional
    public ReportingViews.BlockView blockUser(UUID blockerId, UUID blockedId) {
        requireActiveUser(blockerId);
        try {
            ReportingRules.validateDistinctParticipants(blockerId, blockedId, "SELF_BLOCK_FORBIDDEN");
        } catch (IllegalArgumentException ex) {
            throw new ApiProblemException(422, ex.getMessage(), "Cannot block your own account.");
        }
        userAccountContract.findById(blockedId)
                .orElseThrow(() -> new ApiProblemException(404, "USER_NOT_FOUND", "Target user not found."));
        Instant now = clock.instant();
        BlockEntity block = blockRepository.findByBlockerIdAndBlockedId(blockerId, blockedId)
                .map(existing -> {
                    if (!existing.isActive()) {
                        existing.setActive(true);
                        existing.setUpdatedAt(now);
                        blockRepository.save(existing);
                        recordBlockEvent(existing.getId(), BlockEventEntity.ACTION_BLOCKED, blockerId, now);
                    }
                    return existing;
                })
                .orElseGet(() -> {
                    BlockEntity created = blockRepository.save(new BlockEntity(
                            UUID.randomUUID(), blockerId, blockedId, true, now));
                    recordBlockEvent(created.getId(), BlockEventEntity.ACTION_BLOCKED, blockerId, now);
                    return created;
                });
        return new ReportingViews.BlockView(block.getId(), block.getBlockedId(), block.isActive(), block.getUpdatedAt());
    }

    @Transactional
    public void unblockUser(UUID blockerId, UUID blockedId) {
        BlockEntity block = blockRepository.findByBlockerIdAndBlockedId(blockerId, blockedId)
                .orElseThrow(() -> new ApiProblemException(404, "BLOCK_NOT_FOUND", "Block relationship not found."));
        if (block.isActive()) {
            Instant now = clock.instant();
            block.setActive(false);
            block.setUpdatedAt(now);
            blockRepository.save(block);
            recordBlockEvent(block.getId(), BlockEventEntity.ACTION_UNBLOCKED, blockerId, now);
        }
    }

    @Transactional(readOnly = true)
    public List<ReportingViews.BlockView> listMyBlocks(UUID blockerId) {
        return blockRepository.findByBlockerIdAndActiveTrueOrderByUpdatedAtDesc(blockerId).stream()
                .map(b -> new ReportingViews.BlockView(b.getId(), b.getBlockedId(), b.isActive(), b.getUpdatedAt()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isBlockedBetween(UUID userA, UUID userB) {
        if (userA.equals(userB)) {
            return false;
        }
        return blockRepository.existsActiveBlockBetween(userA, userB);
    }

    @Override
    @Transactional(readOnly = true)
    public Set<UUID> findBlockedPartnerIds(UUID userId) {
        Set<UUID> partnerIds = new HashSet<>();
        for (BlockEntity b : blockRepository.findAllActiveInvolving(userId)) {
            partnerIds.add(b.getBlockerId().equals(userId) ? b.getBlockedId() : b.getBlockerId());
        }
        return Set.copyOf(partnerIds);
    }

    @Override
    @Transactional
    public void recordSessionParticipant(UUID sessionId, UUID userId, String role) {
        var key = new ReportingSessionParticipantEntity.ParticipantKey(sessionId, userId);
        if (!participantRepository.existsById(key)) {
            participantRepository.save(new ReportingSessionParticipantEntity(sessionId, userId, role));
        }
    }

    private void recordBlockEvent(UUID blockId, String action, UUID actorId, Instant now) {
        blockEventRepository.save(new BlockEventEntity(UUID.randomUUID(), blockId, action, actorId, null, now));
        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "block",
                blockId,
                BlockEventEntity.ACTION_BLOCKED.equals(action) ? "reporting.user_blocked" : "reporting.user_unblocked",
                "{\"actorId\":\"" + actorId + "\"}",
                now));
    }

    private void requireActiveUser(UUID userId) {
        UserSnapshot user = userAccountContract.findById(userId)
                .orElseThrow(() -> new ApiProblemException(404, "USER_NOT_FOUND", "User account not found."));
        if (!user.isMarketplaceEligible()) {
            throw new ApiProblemException(403, "ACCOUNT_UNAVAILABLE", "Account must be active.");
        }
    }

    private ReportingViews.ReportView toReportView(ReportEntity r) {
        return new ReportingViews.ReportView(
                r.getId(), r.getSubjectUserId(), r.getSessionId(), r.getCategoryId(),
                r.getSeverity(), r.getDescription(), r.getStatus(), r.getCreatedAt());
    }
}
