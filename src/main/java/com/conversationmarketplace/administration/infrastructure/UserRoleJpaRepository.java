package com.conversationmarketplace.administration.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRoleJpaRepository extends JpaRepository<UserRoleEntity, UUID> {
    List<UserRoleEntity> findByUserId(UUID userId);

    Optional<UserRoleEntity> findByUserIdAndRole_Code(UUID userId, String roleCode);

    boolean existsByUserIdAndRole_Code(UUID userId, String roleCode);
}
