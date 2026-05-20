package com.team8.backend.domain.oauth.entity

import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import java.util.Locale

enum class OAuthProvider {
    GOOGLE,
    NAVER,
    ;

    fun pathName(): String = name.lowercase(Locale.getDefault())

    companion object {
        fun from(value: String): OAuthProvider =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) }
                ?: throw CustomException(ErrorCode.UNSUPPORTED_OAUTH_PROVIDER)
    }
}
