package com.team8.backend.domain.oauth.repository

import com.team8.backend.domain.oauth.entity.OAuthAccount
import com.team8.backend.domain.oauth.entity.OAuthProvider
import org.springframework.data.jpa.repository.JpaRepository

interface OAuthAccountRepository : JpaRepository<OAuthAccount, Long> {
    fun findByProviderAndOauthId(
        provider: OAuthProvider,
        oauthId: String,
    ): OAuthAccount?

    fun existsByUser_UserIdAndProvider(
        userId: Long,
        provider: OAuthProvider,
    ): Boolean
}
