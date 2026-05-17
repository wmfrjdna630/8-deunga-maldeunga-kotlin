package com.team8.backend.global.websocket

import lombok.Getter
import lombok.extern.slf4j.Slf4j
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.server.ServerHttpRequest
import org.springframework.http.server.ServerHttpResponse
import org.springframework.stereotype.Component
import org.springframework.web.socket.WebSocketHandler
import org.springframework.web.socket.server.HandshakeInterceptor
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger


@Component
class WebSocketConnectionInterceptor(
    // IP별 동시 연결 수
    @param:Value("\${websocket.max-connections-per-ip}")
    private val maxConnections: Int
) : HandshakeInterceptor {
    val connectionCount: MutableMap<String, AtomicInteger> = ConcurrentHashMap<String, AtomicInteger>()

    override fun beforeHandshake(
        request: ServerHttpRequest,
        response: ServerHttpResponse,
        wsHandler: WebSocketHandler,
        attributes: MutableMap<String, Any>
    ): Boolean {
        val ip = request.remoteAddress
            //test에선
            ?.address
            ?.hostAddress
            ?: run {
                logger.warn("RemoteAddress is null")
                return false
            }

        attributes["ip"] = ip

        //log
        val count = connectionCount.computeIfAbsent(ip) {
            AtomicInteger(0)
        }
        logger.info("[WS-Interceptor] IP: {}, current: {}", ip, count.get())

//        //check
//        if (count.get() >= maxConnections) {
//            logger.warn("[WS-Interceptor] connection limit exceeded: {}", ip)
//            return false
//
//        }
//
//        //update
//        val current = count.incrementAndGet()
//        logger.info("[WS-Interceptor] connection accepted: {} -> {}", ip, current)
//        return true

        var current = count.incrementAndGet()
        if(current > maxConnections) {
            count.decrementAndGet()
            logger.warn("[WS-Interceptor] connection limit exceeded: {}", ip)
            return false
        }

        logger.info("[WS-Interceptor] connection accepted: {} -> {}", ip, current)
        return true

    }
    override fun afterHandshake(
        request: ServerHttpRequest,
        response: ServerHttpResponse,
        wsHandler: WebSocketHandler,
        exception: Exception?
    ) = Unit

    companion object {
        private val logger =
            org.slf4j.LoggerFactory.getLogger(WebSocketConnectionInterceptor::class.java)
    }
}