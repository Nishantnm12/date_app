package com.conversationmarketplace.listenerprofiles.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface VoiceAssetJpaRepository extends JpaRepository<VoiceAssetEntity, UUID> {
    Optional<VoiceAssetEntity> findTopByApplicationIdOrderByCreatedAtDesc(UUID applicationId);

    Optional<VoiceAssetEntity> findTopByUserIdAndReviewStatusOrderByCreatedAtDesc(UUID userId, String reviewStatus);

    Optional<VoiceAssetEntity> findByIdAndApplicationId(UUID id, UUID applicationId);
}
