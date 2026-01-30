package com.practice1.benchmark;

import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import reactor.core.Disposable;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

@Service
public class BenchmarkService {

    private final WebClient webClient = WebClient.create("http://localhost:8080");

    // ── 공통 유틸 ──
    private long usedMemory() {
        return Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
    }

    private int threadCount() {
        return Thread.activeCount();
    }

    private void forceGC() {
        System.gc();
        try { Thread.sleep(500); } catch (InterruptedException ignored) {}
        System.gc();
        try { Thread.sleep(500); } catch (InterruptedException ignored) {}
    }

    // ── HTTP 벤치마크 ──
    public BenchmarkResult benchmarkHttp(int count) throws Exception {
        // warmup
        for (int i = 0; i < 10; i++) {
            webClient.get().uri("/api/hello").retrieve().bodyToMono(String.class).block();
        }

        forceGC();
        long baseMem = usedMemory();
        int baseThreads = threadCount();

        // 동시 요청 발사 후 유지
        CountDownLatch latch = new CountDownLatch(count);
        CountDownLatch holdLatch = new CountDownLatch(1);
        for (int i = 0; i < count; i++) {
            CompletableFuture.runAsync(() -> {
                webClient.get().uri("/api/hello").retrieve().bodyToMono(String.class).block();
                latch.countDown();
                try { holdLatch.await(5, TimeUnit.SECONDS); } catch (InterruptedException ignored) {}
            });
        }
        latch.await(10, TimeUnit.SECONDS);
        Thread.sleep(500);

        long duringMem = usedMemory();
        int duringThreads = threadCount();

        holdLatch.countDown();
        Thread.sleep(2000);
        forceGC();

        long afterMem = usedMemory();
        int afterThreads = threadCount();

        return BenchmarkResult.builder()
                .protocol("HTTP")
                .connections(count)
                .baselineMemoryBytes(baseMem)
                .duringMemoryBytes(duringMem)
                .afterMemoryBytes(afterMem)
                .memoryDeltaBytes(duringMem - baseMem)
                .baselineThreads(baseThreads)
                .duringThreads(duringThreads)
                .afterThreads(afterThreads)
                .threadDelta(duringThreads - baseThreads)
                .perConnectionMemoryBytes(count > 0 ? (duringMem - baseMem) / count : 0)
                .build();
    }

    // ── SSE (SseEmitter) 벤치마크 ──
    public BenchmarkResult benchmarkSseEmitter(int count) throws Exception {
        forceGC();
        long baseMem = usedMemory();
        int baseThreads = threadCount();

        List<Disposable> disposables = new ArrayList<>();
        CountDownLatch connected = new CountDownLatch(count);
        for (int i = 0; i < count; i++) {
            Disposable d = webClient.get().uri("/api/sse/stream")
                    .retrieve()
                    .bodyToFlux(String.class)
                    .doOnSubscribe(s -> connected.countDown())
                    .subscribe();
            disposables.add(d);
        }
        connected.await(10, TimeUnit.SECONDS);
        Thread.sleep(2000);

        long duringMem = usedMemory();
        int duringThreads = threadCount();

        disposables.forEach(Disposable::dispose);
        Thread.sleep(2000);
        forceGC();

        long afterMem = usedMemory();
        int afterThreads = threadCount();

        return BenchmarkResult.builder()
                .protocol("SSE (SseEmitter)")
                .connections(count)
                .baselineMemoryBytes(baseMem)
                .duringMemoryBytes(duringMem)
                .afterMemoryBytes(afterMem)
                .memoryDeltaBytes(duringMem - baseMem)
                .baselineThreads(baseThreads)
                .duringThreads(duringThreads)
                .afterThreads(afterThreads)
                .threadDelta(duringThreads - baseThreads)
                .perConnectionMemoryBytes(count > 0 ? (duringMem - baseMem) / count : 0)
                .build();
    }

    // ── SSE (Flux) 벤치마크 ──
    public BenchmarkResult benchmarkSseFlux(int count) throws Exception {
        forceGC();
        long baseMem = usedMemory();
        int baseThreads = threadCount();

        List<Disposable> disposables = new ArrayList<>();
        CountDownLatch connected = new CountDownLatch(count);
        for (int i = 0; i < count; i++) {
            Disposable d = webClient.get().uri("/api/sse/flux")
                    .retrieve()
                    .bodyToFlux(String.class)
                    .doOnSubscribe(s -> connected.countDown())
                    .subscribe();
            disposables.add(d);
        }
        connected.await(10, TimeUnit.SECONDS);
        Thread.sleep(2000);

        long duringMem = usedMemory();
        int duringThreads = threadCount();

        disposables.forEach(Disposable::dispose);
        Thread.sleep(2000);
        forceGC();

        long afterMem = usedMemory();
        int afterThreads = threadCount();

        return BenchmarkResult.builder()
                .protocol("SSE (Flux)")
                .connections(count)
                .baselineMemoryBytes(baseMem)
                .duringMemoryBytes(duringMem)
                .afterMemoryBytes(afterMem)
                .memoryDeltaBytes(duringMem - baseMem)
                .baselineThreads(baseThreads)
                .duringThreads(duringThreads)
                .afterThreads(afterThreads)
                .threadDelta(duringThreads - baseThreads)
                .perConnectionMemoryBytes(count > 0 ? (duringMem - baseMem) / count : 0)
                .build();
    }

    // ── WebSocket 벤치마크 ──
    public BenchmarkResult benchmarkWebSocket(int count) throws Exception {
        forceGC();
        long baseMem = usedMemory();
        int baseThreads = threadCount();

        StandardWebSocketClient client = new StandardWebSocketClient();
        List<WebSocketSession> sessions = new ArrayList<>();
        CountDownLatch connected = new CountDownLatch(count);

        for (int i = 0; i < count; i++) {
            CompletableFuture<WebSocketSession> future = client.execute(
                    new TextWebSocketHandler() {
                        @Override
                        public void afterConnectionEstablished(WebSocketSession session) {
                            connected.countDown();
                        }
                    },
                    new WebSocketHttpHeaders(),
                    URI.create("ws://localhost:8080/ws/websocket")
            );
            try {
                sessions.add(future.get(5, TimeUnit.SECONDS));
            } catch (Exception e) {
                // connection failed, continue
            }
        }
        connected.await(10, TimeUnit.SECONDS);
        Thread.sleep(2000);

        long duringMem = usedMemory();
        int duringThreads = threadCount();

        // 메시지 전송 테스트
        for (WebSocketSession session : sessions) {
            if (session.isOpen()) {
                // STOMP CONNECT frame
                session.sendMessage(new TextMessage("CONNECT\naccept-version:1.1\n\n\0"));
            }
        }
        Thread.sleep(1000);

        for (WebSocketSession session : sessions) {
            try { session.close(); } catch (Exception ignored) {}
        }
        Thread.sleep(2000);
        forceGC();

        long afterMem = usedMemory();
        int afterThreads = threadCount();

        return BenchmarkResult.builder()
                .protocol("WebSocket (STOMP)")
                .connections(count)
                .baselineMemoryBytes(baseMem)
                .duringMemoryBytes(duringMem)
                .afterMemoryBytes(afterMem)
                .memoryDeltaBytes(duringMem - baseMem)
                .baselineThreads(baseThreads)
                .duringThreads(duringThreads)
                .afterThreads(afterThreads)
                .threadDelta(duringThreads - baseThreads)
                .perConnectionMemoryBytes(count > 0 ? (duringMem - baseMem) / count : 0)
                .build();
    }
}
