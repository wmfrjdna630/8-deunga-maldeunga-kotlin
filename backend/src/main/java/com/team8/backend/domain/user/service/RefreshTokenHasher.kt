package com.team8.backend.domain.user.service

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.NoSuchAlgorithmException
import java.util.HexFormat
import org.springframework.stereotype.Component

@Component
class RefreshTokenHasher {
    fun hash(refreshToken: String): String {
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            val hashed = digest.digest(refreshToken.toByteArray(StandardCharsets.UTF_8))
            return HexFormat.of().formatHex(hashed)
        } catch (e: NoSuchAlgorithmException) {
            throw IllegalStateException("SHA-256 is not available", e)
        }
    }
}
