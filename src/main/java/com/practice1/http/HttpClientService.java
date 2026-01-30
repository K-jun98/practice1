package com.practice1.http;

import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.Map;

@Service
public class HttpClientService {

    private final WebClient webClient = WebClient.create("https://jsonplaceholder.typicode.com");

    @SuppressWarnings("unchecked")
    public Map<String, Object> getPostSync(Long id) {
        return webClient.get()
                .uri("/posts/{id}", id)
                .retrieve()
                .bodyToMono(Map.class)
                .block();
    }

    @SuppressWarnings("unchecked")
    public Mono<Map> getPostAsync(Long id) {
        return webClient.get()
                .uri("/posts/{id}", id)
                .retrieve()
                .bodyToMono(Map.class);
    }
}
