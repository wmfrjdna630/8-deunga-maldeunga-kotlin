package com.team8.backend.domain.order.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Slf4j
@Service
public class PortOneService {

    // 포트원 V1 API key인데 혹시 몰라서 남겨둠
    @Value("${portone.api-key}")
    private String apiKey;

    // 포트원 V2 API 인증 정보
    @Value("${portone.api-secret}")
    private String apiSecret;

    // 포트원 V2 API 엔드포인트 설정
    private final RestClient restClient = RestClient.create("https://api.portone.io");

    // 포트원 V2 API Access Token 발급
    public String getAccessToken() {
        log.info("[PortOne-V2] 인증 토큰 발급 요청 시작");

        // 1. 최신 V2 API 스펙에 맞춘 요청 바디 구성 (카멜케이스 apiSecret 사용)
        Map<String, String> body = Map.of("apiSecret", apiSecret);

        try {
            // 2. 포트원 V2 최신 로그인 API 호출 (/login/api-secret)
            var response = restClient.post()
                    .uri("/login/api-secret")
                    .contentType(MediaType.APPLICATION_JSON) // 명시적 JSON 타입 지정
                    .body(body)
                    .retrieve()
                    .body(Map.class);

            // 3. 응답 유효성 검증: 토큰 존재 여부 확인 (최신 API는 accessToken 응답을 줍니다)
            if (response == null || response.get("accessToken") == null) {
                log.error("[PortOne-V2-Error] 토큰 발급 실패 - 응답 데이터 부재: {}", response);
                throw new RuntimeException("포트원 V2 토큰 발급 실패: 인증 설정을 확인하세요.");
            }

            // 4. 액세스 토큰 반환 및 로깅
            String token = (String) response.get("accessToken");
            log.info("[PortOne-V2-Success] 토큰 발급 완료");
            return token;
        } catch (Exception e) {
            log.error("[PortOne-V2-Error] 토큰 발급 중 시스템 예외 발생: {}", e.getMessage());
            throw e;
        }
    }

    // [시스템] 결제 상세 내역 조회
    public Map<String, Object> getPaymentInfo(String paymentId, String accessToken) {
        // 1. 입력 데이터 정제 (공백 제거)
        String trimmedPaymentId = paymentId.trim();

        try {
            log.info("[PortOne-V2-Request] 결제 상세 정보 조회 시작 - ID: {}", trimmedPaymentId);

            // 2. 포트원 V2 결제 조회 API 호출 (Bearer 토큰 인증)
            var response = restClient.get()
                    .uri("/v2/payments/" + trimmedPaymentId)
                    .header("Authorization", "Bearer " + accessToken)
                    .retrieve()
                    .body(Map.class);

            // 3. 응답 데이터 존재 여부 확인
            if (response == null) {
                log.warn("[PortOne-V2-Warn] 결제 조회 응답이 없습니다. (Null)");
                return null;
            }

            // 4. 내부 결제 데이터(payment) 추출 및 반환
            if (response.get("payment") != null) {
                log.info("[PortOne-V2-Success] 결제 정보 조회 성공 - ID: {}", trimmedPaymentId);
                return (Map<String, Object>) response.get("payment");
            }

            log.error("[PortOne-V2-Error] 결제 데이터 구조가 부적절합니다.");
            return null;
        } catch (org.springframework.web.client.HttpClientErrorException e) {
            log.error("[PortOne-V2-HTTP-Error] 외부 API 에러 - 상태코드: {}, 상세내용: {}",
                    e.getStatusCode(), e.getResponseBodyAsString());
            return null;
        } catch (Exception e) {
            log.error("[PortOne-V2-Error] 조회 중 예상치 못한 시스템 오류 발생: {}", e.getMessage());
            return null;
        }
    }
}
