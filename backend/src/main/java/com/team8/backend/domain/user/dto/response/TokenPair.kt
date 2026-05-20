package com.team8.backend.domain.user.dto.response

data class TokenPair(
    val accessToken: String,
    val refreshToken: String,
)
