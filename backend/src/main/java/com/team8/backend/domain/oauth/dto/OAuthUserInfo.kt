package com.team8.backend.domain.oauth.dto

import com.team8.backend.domain.oauth.entity.OAuthProvider

@JvmRecord
data class OAuthUserInfo(
    @JvmField val provider: OAuthProvider,
    @JvmField val oauthId: String,
    @JvmField val email: String?
)
