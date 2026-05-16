package com.team8.backend.domain.user.service

@JvmRecord
data class RefreshTokenMetadata(@JvmField val userAgent: String?, @JvmField val ipAddress: String?)
