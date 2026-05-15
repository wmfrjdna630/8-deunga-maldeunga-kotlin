package com.team8.backend.global.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link RealtimeProperties}는 YAML/환경 변수 문자열을 그대로 받으므로,
 * 코틀린 변환 시에도 동일한 분기 조건을 테스트로 고정해 두면 리팩터링·병합 시 회귀를 빨리 잡을 수 있습니다.
 */
@DisplayName("RealtimeProperties (실시간 전송 모드 파싱)")
class RealtimePropertiesTest {

    /**
     * null·공백·SSE 계열은 웹소켓 모드가 아님을 명시합니다(기본은 SSE 쪽과 정합).
     */
    @ParameterizedTest(name = "type=\"{0}\" → 웹소켓 모드 아님")
    @NullAndEmptySource
    @ValueSource(strings = {" ", "  ", "sse", "SSE", "Sse", "foo", "http"})
    @DisplayName("null/공백/비웹소켓 문자열 → isWebsocketMode == false")
    void websocketMode_isFalse_forNonWebsocket(String type) {
        RealtimeProperties props = new RealtimeProperties();
        props.setType(type);

        assertThat(props.isWebsocketMode()).isFalse();
    }

    @ParameterizedTest(name = "type=\"{0}\" → 웹소켓 모드")
    @ValueSource(strings = {"websocket", "WebSocket", "WEBSOCKET", " ws ", "WS"})
    @DisplayName("websocket / ws (대소문자·trim) → isWebsocketMode == true")
    void websocketMode_isTrue_forWebsocketAliases(String type) {
        RealtimeProperties props = new RealtimeProperties();
        props.setType(type);

        assertThat(props.isWebsocketMode()).isTrue();
    }

    @Test
    @DisplayName("setter/getter로 type이 그대로 보관되는지 확인 (설정 바인딩 회귀 방지)")
    void type_roundTripsThroughSetter() {
        RealtimeProperties props = new RealtimeProperties();
        props.setType("websocket");

        assertThat(props.getType()).isEqualTo("websocket");
    }
}
