# Spring Boot 통신 방식 학습 계획

## 프로젝트 환경
- Spring Boot 4.0.2 / Java 21
- 패키지: `com.practice1`

---

## 1단계: HTTP 요청 (REST API)

### 목표
기본적인 동기 HTTP 통신을 이해한다.

### 구현 내용

#### 1-1. REST Controller (서버)
- `com.practice1.http.HttpController`
- `GET /api/hello` — 단순 문자열 응답
- `POST /api/message` — JSON 요청 받아서 응답
- `GET /api/users/{id}` — PathVariable 활용

#### 1-2. WebClient를 이용한 외부 API 호출 (클라이언트)
- `com.practice1.http.HttpClientService`
- WebClient로 외부 API(jsonplaceholder 등) 호출 예시
- 동기(`block()`) / 비동기(`subscribe()`) 호출 비교

#### 1-3. 학습 포인트
- `@RestController`, `@GetMapping`, `@PostMapping`
- 요청/응답 DTO 활용
- WebClient 설정 및 사용법

---

## 2단계: SSE (Server-Sent Events)

### 목표
서버에서 클라이언트로 단방향 실시간 데이터 스트리밍을 이해한다.

### 구현 내용

#### 2-1. SSE Controller
- `com.practice1.sse.SseController`
- `GET /api/sse/stream` — `SseEmitter`를 이용한 이벤트 스트림
- 1초 간격으로 서버 시간을 전송하는 예시

#### 2-2. SSE with Flux (WebFlux 방식)
- `com.practice1.sse.SseFluxController`
- `GET /api/sse/flux` — `Flux<ServerSentEvent>`를 이용한 리액티브 SSE
- `text/event-stream` MediaType 활용

#### 2-3. 클라이언트 HTML 페이지
- `src/main/resources/static/sse.html`
- JavaScript `EventSource` API로 SSE 수신

#### 2-4. 학습 포인트
- SSE vs WebSocket 차이 (단방향 vs 양방향)
- `SseEmitter` (서블릿 기반) vs `Flux<ServerSentEvent>` (리액티브 기반)
- 연결 끊김 시 재연결 처리

---

## 3단계: WebSocket

### 목표
클라이언트-서버 간 양방향 실시간 통신을 이해한다.

### 구현 내용

#### 3-1. WebSocket 설정
- `com.practice1.websocket.WebSocketConfig`
- `@EnableWebSocketMessageBroker` 설정
- STOMP 프로토콜 엔드포인트 `/ws` 등록
- 메시지 브로커 prefix 설정 (`/topic`, `/app`)

#### 3-2. WebSocket Controller
- `com.practice1.websocket.ChatController`
- `@MessageMapping("/chat")` — 메시지 수신
- `@SendTo("/topic/messages")` — 구독자에게 브로드캐스트

#### 3-3. 클라이언트 HTML 페이지
- `src/main/resources/static/chat.html`
- SockJS + STOMP.js를 이용한 WebSocket 클라이언트
- 간단한 채팅 UI

#### 3-4. 학습 포인트
- STOMP 프로토콜 구조 (CONNECT, SUBSCRIBE, SEND)
- pub/sub 패턴 (`/topic` = 브로드캐스트, `/queue` = 1:1)
- SockJS fallback 메커니즘

---

## 4단계: 비교 정리

| 항목 | HTTP | SSE | WebSocket |
|------|------|-----|-----------|
| 방향 | 요청-응답 (단발) | 서버→클라이언트 (단방향) | 양방향 |
| 프로토콜 | HTTP/1.1, HTTP/2 | HTTP | WS (upgrade from HTTP) |
| 연결 | 매 요청마다 | 지속 연결 | 지속 연결 |
| 용도 | CRUD API | 알림, 실시간 피드 | 채팅, 게임, 협업 |
| 구현 난이도 | 낮음 | 중간 | 높음 |

---

## 파일 구조 (최종)

```
src/main/java/com/practice1/
├── Practice1Application.java
├── http/
│   ├── HttpController.java
│   └── HttpClientService.java
├── sse/
│   ├── SseController.java
│   └── SseFluxController.java
└── websocket/
    ├── WebSocketConfig.java
    └── ChatController.java

src/main/resources/
├── static/
│   ├── sse.html
│   └── chat.html
└── application.properties
```

---

## 학습 순서 권장
1. HTTP 먼저 구현 → Postman/curl로 테스트
2. SSE 구현 → 브라우저에서 sse.html로 테스트
3. WebSocket 구현 → 브라우저에서 chat.html로 테스트
4. 세 가지 방식의 차이를 직접 체감하며 비교
