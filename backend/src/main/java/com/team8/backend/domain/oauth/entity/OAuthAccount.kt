package com.team8.backend.domain.oauth.entity

import com.team8.backend.domain.user.entity.User
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EntityListeners
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import org.springframework.data.annotation.CreatedDate
import org.springframework.data.jpa.domain.support.AuditingEntityListener
import java.time.LocalDateTime

@Entity
@Table(
    name = "oauth_accounts",
    uniqueConstraints = [
        UniqueConstraint(
            name = "uk_oauth_provider_oauth_id",
            columnNames = ["provider", "oauth_id"],
        ), UniqueConstraint(name = "uk_oauth_user_provider", columnNames = ["user_id", "provider"]),
    ],
)
@EntityListeners(AuditingEntityListener::class)
class OAuthAccount(
    provider: OAuthProvider,
    oauthId: String,
    email: String?,
    user: User,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "oauth_account_id")
    var oauthAccountId: Long? = null
        protected set

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    var provider: OAuthProvider = provider
        protected set

    @Column(name = "oauth_id", nullable = false)
    var oauthId: String = oauthId
        protected set

    var email: String? = email
        protected set

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    var user: User = user
        protected set

    @CreatedDate
    @Column(name = "linked_at", nullable = false)
    var linkedAt: LocalDateTime? = null
        protected set

    companion object {
        @JvmStatic
        fun link(
            provider: OAuthProvider,
            oauthId: String,
            email: String?,
            user: User,
        ): OAuthAccount = OAuthAccount(provider, oauthId, email, user)
    }
}
