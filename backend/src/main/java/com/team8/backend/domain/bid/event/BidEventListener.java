package com.team8.backend.domain.bid.event;

import com.team8.backend.domain.bid.event.publisher.BidPushPublisher;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Component
@RequiredArgsConstructor
public class BidEventListener {

    private static final Logger log = LoggerFactory.getLogger(BidEventListener.class);

    private final BidPushPublisher bidPushPublisher;

    @EventListener
    public void handle(BidEvent event) {

        log.info("[BidEventListener] 이벤트 수신 : {}", event.getBidedAt());

        try {
            bidPushPublisher.publish(event);
        } catch (Exception e) {
            log.error("[BidEventListener] 메시지 전송 실패", e);
        }
    }
}