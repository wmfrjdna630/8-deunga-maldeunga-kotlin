package com.team8.backend.domain.user.entity

import jakarta.persistence.CollectionTable
import jakarta.persistence.Column
import jakarta.persistence.ElementCollection
import jakarta.persistence.Entity
import jakarta.persistence.EntityListeners
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.Table
import org.springframework.data.annotation.CreatedDate
import org.springframework.data.jpa.domain.support.AuditingEntityListener
import java.time.LocalDateTime

@Entity
@Table(name = "users")
@EntityListeners(AuditingEntityListener::class)
class User private constructor(
    email: String,
    password: String,
    role: UserRole,
    nickname: String,
    address: String?,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    var userId: Long? = null
        protected set

    @Column(nullable = false, unique = true)
    var email: String = email
        protected set

    @Column(nullable = false)
    var password: String = password
        protected set

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var role: UserRole = role
        protected set

    @Column(nullable = false)
    var nickname: String = nickname
        protected set

    var address: String? = address
        protected set

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_permissions", joinColumns = [JoinColumn(name = "user_id")])
    @Enumerated(
        EnumType.STRING,
    )
    var permissions: MutableSet<UserPermission> = mutableSetOf()
        protected set

    @CreatedDate
    @Column(name = "created_at", nullable = false)
    lateinit var createdAt: LocalDateTime

    fun updateProfile(
        nickname: String,
        address: String?,
    ) {
        this.nickname = nickname
        this.address = address
    }

    fun grantPermission(permission: UserPermission) {
        permissions.add(permission)
    }

    fun hasPermission(permission: UserPermission): Boolean = permissions.contains(permission)

    companion object {
        @JvmStatic
        fun create(
            email: String,
            password: String,
            nickname: String,
            address: String?,
        ): User = User(email, password, UserRole.ROLE_USER, nickname, address)

        fun createOAuth(
            email: String,
            password: String,
            nickname: String,
        ): User = User(email, password, UserRole.ROLE_USER, nickname, null)

        @JvmStatic
        fun createAdmin(
            email: String,
            password: String,
            nickname: String,
            address: String,
        ): User = User(email, password, UserRole.ROLE_ADMIN, nickname, address)
    }
}
