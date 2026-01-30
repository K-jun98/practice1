package com.practice1.http;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.Map;

@RestController
@RequestMapping("/api/external")
@RequiredArgsConstructor
public class HttpClientController {

    private final HttpClientService httpClientService;

    @GetMapping("/posts/{id}/sync")
    public Map<String, Object> getPostSync(@PathVariable Long id) {
        return httpClientService.getPostSync(id);
    }

    @SuppressWarnings("unchecked")
    @GetMapping("/posts/{id}/async")
    public Mono<Map> getPostAsync(@PathVariable Long id) {
        return httpClientService.getPostAsync(id);
    }
}
