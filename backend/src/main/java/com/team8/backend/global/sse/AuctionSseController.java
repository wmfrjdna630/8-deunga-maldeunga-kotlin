package com.team8.backend.global.sse;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;

@RestController
@RequestMapping("/api/sse/auction")
@RequiredArgsConstructor
public class AuctionSseController {

    private final AuctionSseEmitterRegistry registry;

    @GetMapping("/{auctionId}")
    public SseEmitter connect(@PathVariable Long auctionId) {

        SseEmitter emitter = new SseEmitter(Long.MAX_VALUE);

        registry.save(auctionId, emitter);

        //연결 종료 시 해당 emitter만 제거
        emitter.onCompletion(() ->
                registry.remove(auctionId, emitter));

        emitter.onTimeout(() ->
                registry.remove(auctionId, emitter));

        emitter.onError(e ->
                registry.remove(auctionId, emitter));

        try {

            emitter.send(
                    SseEmitter.event()
                            .comment("keep-alive")
                            .name("connect")
                            .data("connected")
            );

        } catch (IOException e) {

            registry.remove(auctionId, emitter);
        }

        return emitter;
    }
}