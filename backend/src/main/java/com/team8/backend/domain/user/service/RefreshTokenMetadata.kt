package com.team8.backend.domain.user.service

data class RefreshTokenMetadata(
    @JvmField val userAgent: String?,
    @JvmField val ipAddress: String?,
)
