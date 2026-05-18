package com.team8.backend.webSocket

import com.team8.backend.global.websocket.WebSocketConnectionInterceptor
import com.team8.backend.global.websocket.WebSocketDisconnectListener
import java.util.concurrent.atomic.AtomicInteger
import org.assertj.core.api.Assertions
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.function.Executable
import org.mockito.junit.jupiter.MockitoExtension
import org.springframework.messaging.simp.stomp.StompCommand
import org.springframework.messaging.simp.stomp.StompHeaderAccessor
import org.springframework.messaging.support.MessageBuilder
import org.springframework.test.util.ReflectionTestUtils
import org.springframework.web.socket.CloseStatus
import org.springframework.web.socket.messaging.SessionDisconnectEvent

@ExtendWith(MockitoExtension::class)
internal class WebSocketDisconnectListenerTest {
    private lateinit var interceptor: WebSocketConnectionInterceptor
    private lateinit var disconnectListener: WebSocketDisconnectListener

    @BeforeEach
    fun setUp() {
        interceptor = WebSocketConnectionInterceptor(0)
        ReflectionTestUtils.setField(interceptor, "maxConnections", 3)
        disconnectListener = WebSocketDisconnectListener(interceptor)
    }

    @Test
    @DisplayName("연결 해제 → 해당 IP 카운터 1 감소")
    fun handleDisconnect_decreasesCounter() {
        val ip = "192.168.1.1"
        interceptor.connectionCount[ip] = AtomicInteger(2)

        val event = buildDisconnectEvent(ip)
        disconnectListener.handleDisconnect(event)

        Assertions.assertThat(interceptor.connectionCount[ip]?.get() ?: 0).isEqualTo(1)
    }

    @Test
    @DisplayName("카운터가 0이 되면 IP 맵에서 제거 (메모리 정리)")
    fun handleDisconnect_removesEntryWhenZero() {
        val ip = "10.0.0.5"
        interceptor.connectionCount.put(ip, AtomicInteger(1))

        val event = buildDisconnectEvent(ip)
        disconnectListener.handleDisconnect(event)

        Assertions.assertThat<String, AtomicInteger>(interceptor.connectionCount).doesNotContainKey(ip)
    }

    @Test
    @DisplayName("sessionAttributes에 ip 없으면 아무것도 하지 않음")
    fun handleDisconnect_noIpAttribute_doesNothing() {
        // ip 없이 빈 attributes
        val event = buildDisconnectEvent(null)

        // 예외 없이 정상 종료
        org.junit.jupiter.api.Assertions.assertDoesNotThrow(
            Executable { disconnectListener.handleDisconnect(event) },
        )
    }

    @Test
    @DisplayName("카운터가 없는 IP 연결 해제 → NPE 없이 warn 로그만 출력")
    fun handleDisconnect_noCounter_doesNotThrow() {
        val ip = "99.99.99.99"
        // 카운터 없이 disconnect
        val event = buildDisconnectEvent(ip)

        org.junit.jupiter.api.Assertions.assertDoesNotThrow(
            Executable { disconnectListener.handleDisconnect(event) },
        )
    }

    // ═══════════════════════════════════════════════
    // 헬퍼
    // ═══════════════════════════════════════════════

    /**
     * STOMP DISCONNECT 메시지를 감싼 SessionDisconnectEvent 생성.
     * ip가 null이면 sessionAttributes에 ip 키를 넣지 않음.
     */
    private fun buildDisconnectEvent(ip: String?): SessionDisconnectEvent {
        val accessor = StompHeaderAccessor.create(StompCommand.DISCONNECT)
        val sessionAttributes: MutableMap<String, Any> = HashMap()
        if (ip != null) {
            sessionAttributes["ip"] = ip
        }
        accessor.sessionAttributes = sessionAttributes
        accessor.sessionId = "test-session-id"

        val message =
            MessageBuilder
                .withPayload(ByteArray(0))
                .copyHeaders(accessor.toMap())
                .build()

        return SessionDisconnectEvent(this, message, "test-session-id", CloseStatus.NORMAL)
    }
}
