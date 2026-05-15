package com.team8.backend.domain.user.entity;

import jakarta.persistence.*;
import lombok.Getter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "users")
@Getter
@EntityListeners(AuditingEntityListener.class)
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Long userId;

    @Column(nullable = false, unique = true)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UserRole role;

    @Column(nullable = false)
    private String password;

    @Column(nullable = false)
    private String nickname;

    @CreatedDate
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    private String address;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_permissions", joinColumns = @JoinColumn(name = "user_id"))
    @Enumerated(EnumType.STRING)
    private final Set<UserPermission> permissions = new HashSet<>();

    protected User() {}

    private User(String email, String password, UserRole role, String nickname, String address) {
        this.email = email;
        this.password = password;
        this.role = role;
        this.nickname = nickname;
        this.address = address;
    }

    public static User create(String email, String password, String nickname, String address) {
        return new User(email, password, UserRole.ROLE_USER, nickname, address);
    }

    public static User createOAuth(String email, String password, String nickname) {
        return new User(email, password, UserRole.ROLE_USER, nickname, null);
    }

    public static User createAdmin(String email, String password, String nickname, String address) {
        return new User(email, password, UserRole.ROLE_ADMIN, nickname, address);
    }

    public void updateProfile(String nickname, String address) {
        this.nickname = nickname;
        this.address = address;
    }

    public void grantPermission(UserPermission permission) {
        this.permissions.add(permission);
    }

    public boolean hasPermission(UserPermission permission) {
        return this.permissions.contains(permission);
    }
}
