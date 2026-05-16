package com.team8.backend.domain.oauth.entity

import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import java.util.*
import java.util.function.Supplier

enum class OAuthProvider {
    GOOGLE,
    NAVER;

    fun pathName(): String {
        return name.lowercase(Locale.getDefault())
    }

    companion object {
        fun from(value: String): OAuthProvider {
            return Arrays.stream(entries.toTypedArray())
                .filter { provider: OAuthProvider? -> provider!!.name.equals(value, ignoreCase = true) }
                .findFirst()
                .orElseThrow(Supplier { CustomException(ErrorCode.UNSUPPORTED_OAUTH_PROVIDER) })
        }
    }
}
