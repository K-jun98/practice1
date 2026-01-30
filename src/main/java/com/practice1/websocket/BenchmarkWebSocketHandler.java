package com.practice1.websocket;

import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.time.LocalDateTime;

public class BenchmarkWebSocketHandler extends TextWebSocketHandler {

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        Thread.startVirtualThread(() -> {
            try {
                for (int i = 1; i <= 10; i++) {
                    if (!session.isOpen()) break;
                    session.sendMessage(new TextMessage(
                            "Server time: " + LocalDateTime.now()));
                    Thread.sleep(1000);
                }
                if (session.isOpen()) session.close(CloseStatus.NORMAL);
            } catch (IOException | InterruptedException ignored) {
            }
        });
    }
}
