package com.team8.backend.global.config

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.stereotype.Component

@Component
@ConfigurationProperties(prefix = "realtime") // application.yml의 realtime.* 설정값 매핑
class RealtimeProperties {
    /**
     * 실시간 통신 방식 설정값
     * 예:
=     * realtime.type=sse
     * realtime.type=websocket
     * SSE, WS 같은 레거시 값도 허용
     * null, 공백, 그 외 값은 모두 false(SSE 모드 취급)
     * */

    var type: String? = "sse"
        // yml 에 값이 없을 경우에도 type을 sse로 지정
        set(value) {
            field = value?.ifBlank { "sse" } ?: "sse"
        }

    val isWebsocketMode: Boolean

        get() =
            when (type?.trim()?.lowercase()) {
                "websocket", "ws" -> true
                else -> false
            }
}
