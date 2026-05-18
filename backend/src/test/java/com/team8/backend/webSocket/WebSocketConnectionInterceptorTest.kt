package com.team8.backend.webSocket

import com.team8.backend.global.websocket.WebSocketConnectionInterceptor
import java.net.InetAddress
import java.net.InetSocketAddress
import org.assertj.core.api.Assertions
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.mockito.BDDMockito
import org.mockito.Mockito
import org.springframework.http.server.ServerHttpRequest
import org.springframework.http.server.ServerHttpResponse
import org.springframework.test.util.ReflectionTestUtils
import org.springframework.web.socket.WebSocketHandler

internal class WebSocketConnectionInterceptorTest {
    private lateinit var interceptor: WebSocketConnectionInterceptor
    private lateinit var request: ServerHttpRequest
    private lateinit var response: ServerHttpResponse
    private lateinit var wsHandler: WebSocketHandler
    private lateinit var attributes: MutableMap<String, Any>

    @BeforeEach
    fun setUp() {
        interceptor = WebSocketConnectionInterceptor(0)
        // @Value 필드 직접 주입 (스프링 컨텍스트 없이)
        ReflectionTestUtils.setField(interceptor, "maxConnections", 3)

        request = Mockito.mock<ServerHttpRequest>(ServerHttpRequest::class.java)
        response = Mockito.mock<ServerHttpResponse>(ServerHttpResponse::class.java)
        wsHandler = Mockito.mock<WebSocketHandler>(WebSocketHandler::class.java)
        attributes = HashMap()
    }

    // ═══════════════════════════════════════════════
    // beforeHandshake
    // ═══════════════════════════════════════════════
    @Nested
    @DisplayName("beforeHandshake")
    internal inner class BeforeHandshake {
        @Test
        @DisplayName("첫 연결 → true 반환, 카운터 1 증가")
        @Throws(Exception::class)
        fun firstConnection_allowed() {
            givenRemoteAddress("192.168.1.1")

            val result = interceptor.beforeHandshake(request, response, wsHandler, attributes)

            Assertions.assertThat(result).isTrue()
            Assertions.assertThat(attributes.get("ip")).isEqualTo("192.168.1.1")
            Assertions.assertThat(interceptor.connectionCount.get("192.168.1.1")?.get() ?: 0).isEqualTo(1)
        }

        @Test
        @DisplayName("maxConnections 미만 연결 → 모두 허용")
        @Throws(Exception::class)
        fun belowLimit_allAllowed() {
            givenRemoteAddress("10.0.0.1")

            for (i in 0..2) {
                val result = interceptor.beforeHandshake(request, response, wsHandler, HashMap())
                Assertions.assertThat(result).isTrue()
            }
            Assertions.assertThat(interceptor.connectionCount.get("10.0.0.1")?.get() ?: 0).isEqualTo(3)
        }

        @Test
        @DisplayName("maxConnections 초과 시도 → false 반환, 카운터 증가 없음")
        @Throws(Exception::class)
        fun overLimit_rejected() {
            givenRemoteAddress("10.0.0.2")
            // maxConnections = 3 → 3번 채우기
            for (i in 0..2) {
                interceptor.beforeHandshake(request, response, wsHandler, HashMap())
            }

            // 4번째 시도
            val result = interceptor.beforeHandshake(request, response, wsHandler, attributes)

            Assertions.assertThat(result).isFalse()
            Assertions.assertThat(interceptor.connectionCount.get("10.0.0.2")?.get() ?: 0).isEqualTo(3)
        }

        @Test
        @DisplayName("remoteAddress가 null → false 반환")
        fun nullRemoteAddress_rejected() {
            BDDMockito.given<InetSocketAddress?>(request.getRemoteAddress()).willReturn(null)

            val result = interceptor.beforeHandshake(request, response, wsHandler, attributes)

            Assertions.assertThat(result).isFalse()
        }

        @Test
        @DisplayName("서로 다른 IP는 독립적으로 카운팅")
        @Throws(Exception::class)
        fun differentIps_countedIndependently() {
            givenRemoteAddress("1.1.1.1")
            interceptor.beforeHandshake(request, response, wsHandler, HashMap())
            interceptor.beforeHandshake(request, response, wsHandler, HashMap())

            givenRemoteAddress("2.2.2.2")
            interceptor.beforeHandshake(request, response, wsHandler, HashMap())

            Assertions.assertThat(interceptor.connectionCount.get("1.1.1.1")?.get() ?: 0).isEqualTo(2)
            Assertions.assertThat(interceptor.connectionCount.get("2.2.2.2")?.get() ?: 0).isEqualTo(1)
        }
    }

    // ═══════════════════════════════════════════════
    // 헬퍼
    // ═══════════════════════════════════════════════
    @Throws(Exception::class)
    private fun givenRemoteAddress(ip: String?) {
        val address = InetSocketAddress(InetAddress.getByName(ip), 8080)
        BDDMockito.given<InetSocketAddress?>(request.remoteAddress).willReturn(address)
    }
}
