package com.practice1.http;

import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class HttpController {

    @GetMapping("/hello")
    public String hello() {
        return "Hello, Spring!";
    }

    @GetMapping("/hello/slow")
    public String helloSlow() throws InterruptedException {
        Thread.sleep(10_000);
        return "Hello, Spring!";
    }

    @PostMapping("/message")
    public Map<String, String> message(@RequestBody MessageRequest request) {
        return Map.of("echo", request.getMessage());
    }

    @GetMapping("/users/{id}")
    public Map<String, Object> getUser(@PathVariable Long id) {
        return Map.of("id", id, "name", "User " + id);
    }
}
