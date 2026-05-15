package com.team8.backend.global.sse;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class AuctionSseEmitterRegistry {

    // auctionId 마다 연결된 SSE emitter 목록
    private final Map<Long, Set<SseEmitter>> emitters =
            new ConcurrentHashMap<>();

    // emitter 등록
    public void save(Long auctionId, SseEmitter emitter) {

        emitters
                .computeIfAbsent(
                        auctionId,
                        key -> ConcurrentHashMap.newKeySet()
                )
                .add(emitter);
    }

    // auctionId에 연결된 모든 emitter 조회
    public Set<SseEmitter> get(Long auctionId) {

        return emitters.getOrDefault(
                auctionId,
                Set.of()
        );
    }

    // emitter 제거
    public void remove(Long auctionId, SseEmitter emitter) {

        Set<SseEmitter> emitterSet = emitters.get(auctionId);

        if (emitterSet == null) {
            return;
        }

        emitterSet.remove(emitter);

        // 연결이 모두 끊기면 auctionId 제거
        if (emitterSet.isEmpty()) {
            emitters.remove(auctionId);
        }
    }
}