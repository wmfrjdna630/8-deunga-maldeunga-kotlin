package com.team8.backend.domain.oauth.entity;

import com.team8.backend.domain.user.entity.User;
import jakarta.persistence.*;
import lombok.Getter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "oauth_accounts",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_oauth_provider_oauth_id", columnNames = {"provider", "oauth_id"}),
                @UniqueConstraint(name = "uk_oauth_user_provider", columnNames = {"user_id", "provider"})
        }
)
@Getter
@EntityListeners(AuditingEntityListener.class)
public class OAuthAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "oauth_account_id")
    private Long oauthAccountId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OAuthProvider provider;

    @Column(name = "oauth_id", nullable = false)
    private String oauthId;

    private String email;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @CreatedDate
    @Column(name = "linked_at", nullable = false)
    private LocalDateTime linkedAt;

    protected OAuthAccount() {}

    private OAuthAccount(OAuthProvider provider, String oauthId, String email, User user) {
        this.provider = provider;
        this.oauthId = oauthId;
        this.email = email;
        this.user = user;
    }

    public static OAuthAccount link(OAuthProvider provider, String oauthId, String email, User user) {
        return new OAuthAccount(provider, oauthId, email, user);
    }
}
