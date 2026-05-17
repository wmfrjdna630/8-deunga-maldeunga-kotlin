package com.team8.backend.domain.bid.event

import com.team8.backend.domain.bid.event.publisher.BidPushPublisher
import org.slf4j.LoggerFactory
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter.event

@Component
class BidEventListener(
    private val bidPushPublisher: BidPushPublisher,
) {

    @EventListener
    fun handle(event: BidEvent) {
        runCatching {
            log.info("[BidEventListener] 이벤트 수신 : {}", event.bidedAt)

            bidPushPublisher.publish(event)
        }.onFailure {
            log.error("[BidEventListener] 메시지 전송 실패", it)
        }
    }
    companion object {
        private val log = LoggerFactory.getLogger(BidEventListener::class.java)
    }
}