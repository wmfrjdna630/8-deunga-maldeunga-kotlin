package com.team8.backend.domain.oauth.dto

import com.team8.backend.domain.oauth.entity.OAuthProvider

data class OAuthUserInfo(
    val provider: OAuthProvider,
    val oauthId: String,
    val email: String?,
)
