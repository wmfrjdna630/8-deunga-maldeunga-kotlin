package com.team8.backend.global.sse;

import com.team8.backend.global.realtime.AuctionRealtimeEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Set;

@Service
@RequiredArgsConstructor
public class AuctionSsePublisher {

    private final AuctionSseEmitterRegistry registry;

    public void publish(Long auctionId, AuctionRealtimeEvent event) {

        //특정 auctionId를 구독하고 있는 emitter들에게 발행
        Set<SseEmitter> emitters = registry.get(auctionId);

        //일일이 꺼내서 발행
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(
                        SseEmitter.event()
                                .name("auction")
                                .data(event, MediaType.APPLICATION_JSON) //event객체를 json으로 변환해 보내란 뜻
                );
            } catch (Exception e) {
                //예외발생-죽은 emitter 제거
                registry.remove(auctionId, emitter);
            }
        }
    }
}