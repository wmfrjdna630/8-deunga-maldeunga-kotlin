package com.team8.backend.global.websocket

import kotlin.jvm.java
import org.springframework.context.event.EventListener
import org.springframework.messaging.simp.stomp.StompHeaderAccessor
import org.springframework.stereotype.Component
import org.springframework.web.socket.messaging.SessionDisconnectEvent

@Component
class WebSocketDisconnectListener(
    private val interceptor: WebSocketConnectionInterceptor,
) {
    @EventListener
    fun handleDisconnect(event: SessionDisconnectEvent) {
        val accessor = StompHeaderAccessor.wrap(event.message)
        val sessionAttributes = accessor.sessionAttributes ?: return

        // String 으로 안전 캐스팅 후 실패-null이면 return
        val ip = sessionAttributes["ip"] as? String ?: return

        val count =
            interceptor.connectionCount[ip] ?: run {
                logger.warn("[WS-Disconnect] no counter found for ip: {}", ip)
                return
            }

        val updated = count.decrementAndGet()
        logger.info("[WS-Disconnect] disconnected ip: {}, remaining: {}", ip, updated)

        // 🔥 0이면 제거 (메모리 정리)
        if (updated <= 0) {
            interceptor.connectionCount.remove(ip)
        }
    }

    companion object {
        private val logger = org.slf4j.LoggerFactory.getLogger(WebSocketDisconnectListener::class.java)
    }
}
