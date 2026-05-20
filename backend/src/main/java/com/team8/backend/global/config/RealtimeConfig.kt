package com.team8.backend.global.config

import com.team8.backend.domain.bid.event.publisher.BidPushPublisher
import com.team8.backend.domain.bid.event.publisher.RealtimeBidPushPublisher
import com.team8.backend.global.realtime.broadcaster.RealtimeBroadcaster
import com.team8.backend.global.realtime.broadcaster.SseRealtimeBroadcaster
import com.team8.backend.global.realtime.broadcaster.WsRealtimeBroadcaster
import com.team8.backend.global.sse.AuctionSsePublisher
import org.springframework.beans.factory.ObjectProvider
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.messaging.simp.SimpMessagingTemplate

@Configuration // 실시간 통신 관련 Bean 설정 클래스
class RealtimeConfig {
    @Bean
    fun broadcaster(
        properties: RealtimeProperties,
        ssePublisher: AuctionSsePublisher,
        messagingTemplateProvider: ObjectProvider<SimpMessagingTemplate>,
    ): RealtimeBroadcaster {
        if (properties.isWebsocketMode) {
            val messagingTemplate = messagingTemplateProvider.getObject()

            return WsRealtimeBroadcaster(messagingTemplate)
        }

        return SseRealtimeBroadcaster(ssePublisher)
    }

    @Bean
    fun bidPushPublisher(realtimeBroadcaster: RealtimeBroadcaster): BidPushPublisher =
        RealtimeBidPushPublisher(realtimeBroadcaster)
}
