package com.conversationmarketplace.users.infrastructure;

import com.conversationmarketplace.users.contracts.AccountState;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface UserJpaRepository extends JpaRepository<UserEntity, UUID> {
    Page<UserEntity> findByAccountState(AccountState accountState, Pageable pageable);
}
