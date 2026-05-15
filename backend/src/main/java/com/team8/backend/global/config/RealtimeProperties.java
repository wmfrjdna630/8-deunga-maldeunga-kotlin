package com.team8.backend.global.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "realtime") // application.yml의 realtime.* 설정값 매핑
public class RealtimeProperties {

    /**
     * 실시간 통신 방식 설정값
     * 예:
     * realtime.type=sse
     * realtime.type=websocket
     * SSE, WS 같은 레거시 값도 허용
     */
    private String type;

    // 현재 설정이 websocket 모드인지 확인
    public boolean isWebsocketMode() {

        // 설정값이 비어있으면 기본값(SSE 모드) 처리
        if (type == null || type.isBlank()) {
            return false;
        }

        // 공백 제거 및 소문자 변환
        String normalized = type.trim().toLowerCase();

        // websocket 또는 ws 인 경우 websocket 모드로 판단
        return normalized.equals("websocket") || normalized.equals("ws");
    }
}