package com.team8.backend.global.security

import com.team8.backend.global.security.anonymousToken.AnonymousTokenProvider
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

class AnonymousTokenProviderTest {
    private val provider =
        AnonymousTokenProvider(SECRET)

    @Test
    @DisplayName("anonymous token 생성 및 검증 성공")
    fun create_and_validate_token() {
        // 토큰 생성
        val token = provider.createAnonymousToken()

        // 토큰 문자열 존재 검증
        assertThat(token).isNotBlank()

        // 토큰 유효성 검증 성공
        assertThat(provider.validate(token)).isTrue()
    }

    @Test
    @DisplayName("anonymousId 추출 성공")
    fun extract_anonymous_id() {
        // 테스트용 토큰 생성
        val token = provider.createAnonymousToken()

        // 토큰에서 anonymousId 추출
        val anonymousId = provider.getAnonymousId(token)

        // anonymousId 존재 검증
        assertThat(anonymousId).isNotBlank()
    }

    @Test
    @DisplayName("서로 다른 토큰은 서로 다른 anonymousId를 가진다")
    fun tokens_have_different_anonymous_ids() {
        // 서로 다른 토큰 생성
        val token1 = provider.createAnonymousToken()

        val token2 = provider.createAnonymousToken()

        // 각 토큰의 anonymousId 추출
        val anonymousId1 = provider.getAnonymousId(token1)

        val anonymousId2 = provider.getAnonymousId(token2)

        // anonymousId가 서로 다름 검증
        assertThat(anonymousId1).isNotEqualTo(anonymousId2)
    }

    @Test
    @DisplayName("변조된 토큰은 validate 실패")
    fun invalid_token_validation_fail() {
        // 변조된 토큰 준비
        val invalidToken = "invalid.token.test"

        // 유효성 검증 수행
        val result = provider.validate(invalidToken)

        // 검증 실패 확인
        assertThat(result).isFalse()
    }

    @Test
    @DisplayName("빈 토큰은 validate 실패")
    fun blank_token_validation_fail() {
        // 빈 토큰 준비
        val blankToken = ""

        // 유효성 검증 수행
        val result = provider.validate(blankToken)

        // 검증 실패 확인
        assertThat(result).isFalse()
    }

    @Test
    @DisplayName("토큰 payload에 anonymousId 존재")
    fun token_contains_anonymous_id() {
        // 테스트용 토큰 생성
        val token = provider.createAnonymousToken()

        // anonymousId 추출
        val anonymousId = provider.getAnonymousId(token)

        // UUID 형식 검증
        assertThat(anonymousId).matches(
            "^[0-9a-fA-F-]{36}$",
        )
    }

    @Test
    @DisplayName("signature가 변조된 토큰은 검증 실패")
    fun tampered_signature_token_fail() {
        // 정상 토큰 생성
        val token = provider.createAnonymousToken()

        // 마지막 문자 변조
        val replacement = if (token.last() == 'x') "y" else "x"
        val tamperedToken = token.dropLast(1) + replacement

        // 검증 실패 확인
        assertThat(provider.validate(tamperedToken)).isFalse()
    }

    @Test
    @DisplayName("payload가 변조된 토큰은 검증 실패")
    fun tampered_payload_token_fail() {
        // 임의 payload 조작 토큰
        val fakeToken = "ey.fake.payload"

        // 검증 실패 확인
        assertThat(provider.validate(fakeToken)).isFalse()
    }

    @Test
    @DisplayName("매우 긴 비정상 토큰은 검증 실패")
    fun oversized_token_fail() {
        // 비정상적으로 긴 토큰 생성
        val oversizedToken = "a".repeat(10000)

        // 검증 실패 확인
        assertThat(provider.validate(oversizedToken)).isFalse()
    }

    @Test
    @DisplayName("SQL Injection 형태 문자열은 검증 실패")
    fun sql_injection_style_token_fail() {
        // SQL Injection 스타일 문자열
        val maliciousToken =
            "' OR 1=1 --"

        // 검증 실패 확인
        assertThat(
            provider.validate(maliciousToken),
        ).isFalse()
    }

    @Test
    @DisplayName("XSS 형태 문자열은 검증 실패")
    fun xss_style_token_fail() {
        // XSS 스타일 문자열
        val maliciousToken =
            "<script>alert('xss')</script>"

        // 검증 실패 확인
        assertThat(
            provider.validate(maliciousToken),
        ).isFalse()
    }

    @Test
    @DisplayName("정상 토큰에서 anonymousId 추출 가능")
    fun valid_token_extract_id_success() {
        // 정상 토큰 생성
        val token =
            provider.createAnonymousToken()

        // anonymousId 추출
        val anonymousId =
            provider.getAnonymousId(token)

        // UUID 형식 검증
        assertThat(anonymousId)
            .matches(
                "^[0-9a-fA-F-]{36}$",
            )
    }

    companion object {
        private const val SECRET = "test-secret-key-that-is-at-least-32-characters-long-for-hs256"
    }
}
