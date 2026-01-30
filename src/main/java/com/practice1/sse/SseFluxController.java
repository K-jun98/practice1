package com.practice1.sse;

import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/sse")
public class SseFluxController {

    @GetMapping(value = "/flux", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<String>> flux() {
        return Flux.interval(Duration.ofSeconds(1))
                .take(10)
                .map(seq -> ServerSentEvent.<String>builder()
                        .id(String.valueOf(seq + 1))
                        .event("time")
                        .data("Server time: " + LocalDateTime.now())
                        .build());
    }
}
