package com.practice1.benchmark;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/benchmark")
@RequiredArgsConstructor
public class BenchmarkController {

    private final BenchmarkService benchmarkService;

    @GetMapping("/all")
    public Map<String, Object> runAll(@RequestParam(defaultValue = "100") int connections) throws Exception {
        Map<String, Object> results = new LinkedHashMap<>();
        results.put("connections", connections);

        results.put("http", benchmarkService.benchmarkHttp(connections));

        // GC between tests
        System.gc();
        Thread.sleep(2000);

        results.put("sseEmitter", benchmarkService.benchmarkSseEmitter(connections));

        System.gc();
        Thread.sleep(2000);

        results.put("sseFlux", benchmarkService.benchmarkSseFlux(connections));

        System.gc();
        Thread.sleep(2000);

        results.put("websocket", benchmarkService.benchmarkWebSocket(connections));

        return results;
    }

    @GetMapping("/http")
    public BenchmarkResult http(@RequestParam(defaultValue = "100") int connections) throws Exception {
        return benchmarkService.benchmarkHttp(connections);
    }

    @GetMapping("/sse-emitter")
    public BenchmarkResult sseEmitter(@RequestParam(defaultValue = "100") int connections) throws Exception {
        return benchmarkService.benchmarkSseEmitter(connections);
    }

    @GetMapping("/sse-flux")
    public BenchmarkResult sseFlux(@RequestParam(defaultValue = "100") int connections) throws Exception {
        return benchmarkService.benchmarkSseFlux(connections);
    }

    @GetMapping("/websocket")
    public BenchmarkResult websocket(@RequestParam(defaultValue = "100") int connections) throws Exception {
        return benchmarkService.benchmarkWebSocket(connections);
    }
}
