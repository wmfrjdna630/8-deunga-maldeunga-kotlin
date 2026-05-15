package com.team8.backend.domain.oauth.repository;

import com.team8.backend.domain.oauth.entity.OAuthAccount;
import com.team8.backend.domain.oauth.entity.OAuthProvider;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OAuthAccountRepository extends JpaRepository<OAuthAccount, Long> {
    Optional<OAuthAccount> findByProviderAndOauthId(OAuthProvider provider, String oauthId);

    boolean existsByUser_UserIdAndProvider(Long userId, OAuthProvider provider);
}
