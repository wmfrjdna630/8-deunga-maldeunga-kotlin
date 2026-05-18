package com.team8.backend.domain.user.dto.response

data class TokenPair(
    @JvmField val accessToken: String,
    @JvmField val refreshToken: String,
)
