package com.team8.backend.domain.user.dto.response

@JvmRecord
data class TokenPair(@JvmField val accessToken: String, @JvmField val refreshToken: String)
