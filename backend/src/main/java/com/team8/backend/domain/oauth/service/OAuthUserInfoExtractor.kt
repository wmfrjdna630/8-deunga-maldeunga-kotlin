package com.team8.backend.domain.oauth.service

import com.team8.backend.domain.oauth.dto.OAuthUserInfo
import com.team8.backend.domain.oauth.entity.OAuthProvider
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import org.springframework.security.oauth2.core.user.OAuth2User
import org.springframework.stereotype.Component

@Component
class OAuthUserInfoExtractor {
    fun extract(
        registrationId: String,
        principal: OAuth2User,
    ): OAuthUserInfo {
        val provider = OAuthProvider.from(registrationId)
        val attributes = principal.attributes

        return when (provider) {
            OAuthProvider.GOOGLE -> google(attributes)
            OAuthProvider.NAVER -> naver(attributes)
        }
    }

    private fun google(attributes: MutableMap<String, Any>): OAuthUserInfo {
        val oauthId = string(attributes["sub"]) ?: throw CustomException(ErrorCode.OAUTH_PROFILE_FETCH_FAILED)
        return OAuthUserInfo(
            OAuthProvider.GOOGLE,
            oauthId,
            string(attributes["email"]),
        )
    }

    private fun naver(attributes: MutableMap<String, Any>): OAuthUserInfo {
        val responseObject = attributes["response"]
        if (responseObject !is MutableMap<*, *>) {
            throw CustomException(ErrorCode.OAUTH_PROFILE_FETCH_FAILED)
        }
        val oauthId = string(responseObject["id"]) ?: throw CustomException(ErrorCode.OAUTH_PROFILE_FETCH_FAILED)
        return OAuthUserInfo(
            OAuthProvider.NAVER,
            oauthId,
            string(responseObject["email"]),
        )
    }

    private fun string(value: Any?): String? {
        if (value == null) {
            return null
        }
        val stringValue = value.toString()
        return stringValue.ifBlank { null }
    }
}
