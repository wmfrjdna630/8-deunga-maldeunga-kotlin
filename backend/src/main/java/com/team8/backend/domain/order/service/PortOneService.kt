package com.team8.backend.domain.order.service

import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.MediaType
import org.springframework.stereotype.Service
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClient
import org.springframework.web.client.body

@Service
class PortOneService(
    // 포트원 V1 API key인데 혹시 몰라서 남겨둠
    @Value("\${portone.api-key}")
    private val apiKey: String,
    // 포트원 V2 API 인증 정보
    @Value("\${portone.api-secret}")
    private val apiSecret: String,
    // 포트원 V2 API 엔드포인트 설정
    private val restClient: RestClient = RestClient.create("https://api.portone.io"),
) {
    // TODO 패턴 적용한 뒤 다시 확인
    companion object {
        private val log = LoggerFactory.getLogger(PortOneService::class.java)
    }

    val accessToken: String
        // 포트원 V2 API Access Token 발급
        get() {
            log.info("[PortOne-V2] 인증 토큰 발급 요청 시작")

            // 1. 최신 V2 API 스펙에 맞춘 요청 바디 구성 (카멜케이스 apiSecret 사용)
            val body = mapOf("apiSecret" to apiSecret)

            try {
                // 2. 포트원 V2 최신 로그인 API 호출 (/login/api-secret)
                val response =
                    restClient
                        .post()
                        .uri("/login/api-secret")
                        .contentType(MediaType.APPLICATION_JSON) // 명시적 JSON 타입 지정
                        .body(body)
                        .retrieve()
                        .body<Map<String, Any>>()
                // 3. 응답 유효성 검증: 토큰 존재 여부 확인 (최신 API는 accessToken 응답을 줍니다)
                val token =
                    response?.get("accessToken") as? String
                        ?: run {
                            log.error("[PortOne-V2-Error] 토큰 발급 실패 - 응답 데이터 부재 또는 accessToken 없음: {}", response)
                            throw CustomException(ErrorCode.PORTONE_ERROR) // 400-27
                        }

                // 4. 액세스 토큰 반환 및 로깅
                log.info("[PortOne-V2-Success] 토큰 발급 완료")
                return token
            } catch (e: Exception) {
                log.error("[PortOne-V2-Error] 토큰 발급 중 시스템 예외 발생: ${e.message}", e)
                throw CustomException(ErrorCode.PORTONE_ERROR) // 400-27
            }
        }

    // [시스템] 결제 상세 내역 조회
    fun getPaymentInfo(
        paymentId: String,
        accessToken: String?,
    ): Map<String, Any?>? {
        // 1. 입력 데이터 정제 (공백 제거)
        val trimmedPaymentId = paymentId.trim()

        try {
            log.info("[PortOne-V2-Request] 결제 상세 정보 조회 시작 - ID: $trimmedPaymentId")

            // 2. 포트원 V2 결제 조회 API 호출 (Bearer 토큰 인증)
            val response =
                restClient
                    .get()
                    .uri("/v2/payments/$trimmedPaymentId")
                    .header("Authorization", "Bearer $accessToken")
                    .retrieve()
                    .body<Map<String, Any>>()
            // 3. 응답 데이터 존재 여부 확인
            if (response == null) {
                log.error("[PortOne-V2-Error] 결제 조회 응답이 null 입니다. ID: $trimmedPaymentId")
                throw CustomException(ErrorCode.PORTONE_ERROR) // 400-27
            }
            // 4. 내부 결제 데이터(payment) 추출 및 반환
            val paymentData = response["payment"] as? Map<String, Any?>
            if (paymentData != null) {
                log.info("[PortOne-V2-Success] 결제 정보 조회 성공 - ID: $trimmedPaymentId")
                return paymentData
            }

            log.error("[PortOne-V2-Error] 결제 데이터 구조가 부적절합니다.")
            throw CustomException(ErrorCode.PORTONE_ERROR) // 400-27
        } catch (e: HttpClientErrorException) {
            log.error(
                "[PortOne-V2-HTTP-Error] 외부 API 에러 - 상태코드: ${e.statusCode}, 상세내용: ${e.responseBodyAsString}",
            )
            throw CustomException(ErrorCode.PORTONE_ERROR) // 400-27
        } catch (e: Exception) {
            log.error("[PortOne-V2-Error] 조회 중 예상치 못한 시스템 오류 발생: ${e.message}")
            throw CustomException(ErrorCode.PORTONE_ERROR) // 400-27
        }
    }
}
