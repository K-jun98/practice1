# HTTP vs SSE vs WebSocket 서버 부하 비교 — Docker 격리 환경

## 테스트 환경

| 항목 | 값 |
|---|---|
| Framework | Spring Boot 4.0.2 (Tomcat 11) |
| JDK | Eclipse Temurin 21 (Docker 이미지) |
| Container | `practice1-app` |
| **Memory Limit** | **512 MB** |
| **CPU Limit** | **1.0 core** |
| DB | MySQL 8.0 (별도 컨테이너) |
| 동시 연결 수 | **200** |
| 반복 횟수 | **5회** (평균 ± 표준편차) |
| 부하 발생 위치 | 호스트(외부)에서 컨테이너에 요청 |

### 테스트 조건 (공정 비교)

모든 프로토콜에서 **서버가 1초 간격으로 클라이언트에 데이터를 전송**하도록 통일했다.

| 프로토콜 | 엔드포인트 | 서버 동작 |
|---|---|---|
| HTTP | `/api/hello/slow` | `Thread.sleep(10초)` 후 응답 (연결 유지용) |
| SSE (SseEmitter) | `/api/sse/stream` | 1초 간격 `emitter.send()` × 10회 |
| SSE (Flux) | `/api/sse/flux` | `Flux.interval(1초).take(10)` |
| WebSocket | `/ws/benchmark` | Raw WebSocket, 1초 간격 `session.sendMessage()` × 10회 |

> **측정 방법**: 프로토콜마다 **컨테이너를 재시작**하여 이전 테스트의 영향을 완전히 제거했다. 각 프로토콜을 5회 반복 측정하고 평균과 표준편차를 산출했다. 매 반복마다 워밍업(20회 요청) → baseline 측정 → 200개 동시 연결 생성 → 4초 대기 → docker stats 5회 샘플링 평균 + Actuator 측정 순서로 진행했다.

---

## 1. 핵심 결과 요약

| 프로토콜 | Container Mem | JVM Heap 증가 | CPU | JVM 스레드 증가 |
|---|---|---|---|---|
| **HTTP (10s hold)** | 257.0 ± 4.6 MiB | +21.0 MB | 4.36 ± 1.88% | **+179** |
| **SSE (SseEmitter)** | **242.2 ± 2.9 MiB** | +30.4 MB | 8.35 ± 1.59% | +21 |
| **SSE (Flux)** | 264.9 ± 3.3 MiB | +37.9 MB | **14.54 ± 2.36%** | +13 |
| **WebSocket (active)** | 295.4 ± 10.8 MiB | +34.9 MB | 2.49 ± 0.52% | +92 |

> 모든 수치는 5회 반복의 평균 ± 표준편차. 프로토콜별로 컨테이너를 재시작하여 격리 측정. **WebSocket은 이전 idle 테스트(+5.2 MB)와 달리, 데이터 전송 시 메모리/스레드가 크게 증가했다.**

---

## 2. 컨테이너 메모리 상세

### Container Mem (docker stats)

| 프로토콜 | Baseline (idle) | 부하 중 | **증가량** | **연결 당** |
|---|---|---|---|---|
| **HTTP (10s hold)** | ~215 MiB | 257.0 ± 4.6 MiB | **+42.0 MiB** | ~215 KB |
| **SSE (SseEmitter)** | ~215 MiB | 242.2 ± 2.9 MiB | **+27.2 MiB** | ~139 KB |
| **SSE (Flux)** | ~215 MiB | 264.9 ± 3.3 MiB | **+49.9 MiB** | ~256 KB |
| **WebSocket (active)** | ~215 MiB | 295.4 ± 10.8 MiB | **+80.4 MiB** | ~412 KB |

### JVM Heap (Actuator)

| 프로토콜 | Baseline | 부하 중 | **Heap 증가량** | **연결 당** |
|---|---|---|---|---|
| **HTTP** | 136.2 ± 2.5 MB | 157.2 ± 0.4 MB | **+21.0 MB** | ~108 KB |
| **SSE Emitter** | 135.8 ± 1.1 MB | 166.2 ± 0.5 MB | **+30.4 MB** | ~156 KB |
| **SSE Flux** | 134.2 ± 1.3 MB | 172.1 ± 13.4 MB | **+37.9 MB** | ~194 KB |
| **WebSocket** | 135.3 ± 2.4 MB | 170.3 ± 10.3 MB | **+34.9 MB** | ~179 KB |

### 분석

- **SSE Emitter가 Container Mem 기준으로 가장 가볍다** (+27.2 MiB). 가상 스레드는 OS 스레드 스택(~1MB)이 필요 없어 Non-Heap 증가가 적다.
- **HTTP는 Heap은 적지만 Container Mem은 높다** (+42.0 MiB). 200개 Tomcat 스레드의 스택 메모리(~1MB/스레드)가 Non-Heap으로 잡힌다.
- **WebSocket이 가장 무겁다** (+80.4 MiB). 각 연결마다 WebSocketSession 객체 + 가상 스레드 + 전송 버퍼가 필요하고, 표준편차도 ±10.8로 가장 크다.
- **SSE Flux는 Heap 최고** (+37.9 MB). Reactor 연산자 체인 + 타이머 + ServerSentEvent 빌더가 연결마다 생성된다.

---

## 3. CPU 사용량

| 프로토콜 | CPU % | 표준편차 | 원인 |
|---|---|---|---|
| **WebSocket** | 2.49% | ±0.52 | 가상 스레드에서 1초 간격 `sendMessage()` |
| **HTTP** | 4.36% | ±1.88 | 200개 Tomcat 스레드 컨텍스트 스위칭 비용 |
| **SSE Emitter** | 8.35% | ±1.59 | 가상 스레드에서 1초 간격 `emitter.send()` |
| **SSE Flux** | **14.54%** | ±2.36 | Reactor 스케줄러가 200개 타이머 동시 관리 |

### 분석

- **SSE Flux가 CPU를 가장 많이 사용** (14.54%). `Flux.interval()`의 `ScheduledExecutorService` 타이머 200개가 동시에 이벤트를 생성.
- **WebSocket이 SSE Emitter보다 CPU 효율이 좋다** (2.49% vs 8.35%). 둘 다 가상 스레드 + 1초 간격 전송이지만, WebSocket은 프레임 헤더가 2~6 bytes로 가벼운 반면 SSE는 `id:`, `event:`, `data:` 텍스트를 매번 구성해야 한다.
- **HTTP가 4.36%인 것은** `Thread.sleep()`에서 대기 중인 200개 OS 스레드의 스케줄링 오버헤드.

---

## 4. 스레드 사용 패턴

| 프로토콜 | Baseline | 부하 중 | **증가** | 원인 |
|---|---|---|---|---|
| **HTTP** | 36 | **215** | **+179** | Tomcat이 요청마다 전용 OS 스레드 1개 할당. 10초 블로킹 = 1:1 매핑 |
| **SSE Emitter** | 36 | **57** | **+21** | `SseEmitter` 반환 시 Tomcat 스레드 즉시 반환. 가상 스레드가 전송 담당 → 캐리어 스레드 ~21개만 필요 |
| **SSE Flux** | 36 | **49** | **+13** | Reactor 스케줄러가 CPU 코어 수 기반으로 소수 스레드 공유 |
| **WebSocket** | 36 | **128** | **+92** | WebSocket I/O 스레드 + 가상 스레드의 캐리어 스레드. 표준편차 ±32로 변동 큼 |

### 분석

- **HTTP**: 동시 연결 수 ≈ 스레드 수. Tomcat 기본 max-threads(200)가 사실상 동시 접속 한계.
- **SSE Emitter**: 가상 스레드가 캐리어 스레드 위에서 멀티플렉싱되므로 200개 연결에 21개 스레드만 필요.
- **SSE Flux**: Reactor 이벤트 루프 기반으로 스레드 효율 최고 (+13).
- **WebSocket**: 예상보다 스레드가 많다 (+92). Raw WebSocket은 연결마다 NIO 채널을 관리하는 I/O 스레드가 필요하고, `sendMessage()` 호출을 위한 가상 스레드의 캐리어 스레드가 추가된다.

---

## 5. Non-Heap 메모리 분석

| 프로토콜 | Container Mem | JVM Heap | **Non-Heap** | 주요 원인 |
|---|---|---|---|---|
| **HTTP** | 257.0 MiB | 157.2 MB | **~99.8 MB** | 200개 OS 스레드 스택 (~1MB × 200) |
| **SSE Emitter** | 242.2 MiB | 166.2 MB | **~76.0 MB** | 기본 Non-Heap 수준 (스레드 적음) |
| **SSE Flux** | 264.9 MiB | 172.1 MB | **~92.8 MB** | Reactor 내부 버퍼, Direct ByteBuffer |
| **WebSocket** | 295.4 MiB | 170.3 MB | **~125.1 MB** | WebSocket I/O 스레드 스택 + NIO 버퍼 |

> WebSocket의 Non-Heap이 125.1 MB로 가장 높다. 92개 스레드의 스택 메모리 + 각 WebSocket 연결의 NIO ByteBuffer가 Direct Memory 영역을 차지한다.

---

## 6. 512MB 환경 동시 접속 한계 추정

| 프로토콜 | 200 연결 증가량 | 연결 당 | **예상 최대 동시 접속** | **제한 요소** |
|---|---|---|---|---|
| **HTTP** | +42.0 MiB | ~215 KB | **~200** | Tomcat max-threads |
| **SSE Emitter** | +27.2 MiB | ~139 KB | **~2,137** | 메모리 |
| **SSE Flux** | +49.9 MiB | ~256 KB | **~1,160** | 메모리 + CPU |
| **WebSocket** | +80.4 MiB | ~412 KB | **~721** | 메모리 + 스레드 |

> HTTP의 한계는 Tomcat 스레드풀 크기(기본 200)다. SSE Emitter는 가장 많은 동시 접속을 처리할 수 있다. WebSocket은 데이터 전송 시 연결 당 비용이 높아져서, idle 상태의 이론값(~8,000)과 큰 차이를 보인다.

---

## 7. 종합 결론

### 효율 순위 (200개 동시 연결, 서버→클라 1초 간격 데이터 전송 기준)

**컨테이너 메모리 (적을수록 좋음)**
```
SSE Emitter (+27.2 MiB)  <  HTTP (+42.0 MiB)  <  SSE Flux (+49.9 MiB)  <  WebSocket (+80.4 MiB)
```

**CPU (적을수록 좋음)**
```
WebSocket (2.49%)  <  HTTP (4.36%)  <  SSE Emitter (8.35%)  <  SSE Flux (14.54%)
```

**스레드 (적을수록 좋음)**
```
SSE Flux (+13)  <  SSE Emitter (+21)  <  WebSocket (+92)  <<<  HTTP (+179)
```

### 프로토콜별 특성 정리

| | Container Mem | CPU | 스레드 | 양방향 | 자동 재연결 | 적합한 상황 |
|---|---|---|---|---|---|---|
| **HTTP** | 중간 | 중간 | **최악 (+179)** | ✗ | N/A | REST API, 단발성 요청 |
| **SSE Emitter** | **최저** | 중간 | 좋음 (+21) | ✗ | EventSource 내장 | 서버→클라 알림, 로그 |
| **SSE Flux** | 높음 | **최고** | **최고 (+13)** | ✗ | EventSource 내장 | 리액티브 파이프라인 |
| **WebSocket** | **최고** | **최저** | 중간 (+92) | **✓** | 직접 구현 | 채팅, 게임, 양방향 실시간 |

### 핵심 발견

1. **"단방향 서버 푸시"에는 SSE Emitter가 최적이다.** 메모리 최저(+27.2 MiB), 스레드 효율적(+21), 구현도 직관적이다.

2. **WebSocket은 양방향이 필요할 때만 사용해야 한다.** idle 상태에서는 극도로 가볍지만(+5.2 MB), 실제로 데이터를 전송하면 메모리(+80.4 MiB)와 스레드(+92)가 크게 증가한다.

3. **SSE Flux는 CPU 비용이 가장 높다** (14.54%). "리액티브 = 효율적"이라는 인식과 다르게, 다수의 독립적 스트림을 관리할 때 Reactor 스케줄러 오버헤드가 발생한다. 단, 스레드 효율은 +13으로 최고다.

4. **HTTP는 동시 연결 유지에 부적합하다.** 스레드 1:1 매핑으로 인해 Tomcat 기본 200개가 곧 동시 접속 한계다.

---

## 8. 신뢰성 검증

### 측정 반복 일관성 (5회 반복의 표준편차)

| 프로토콜 | Container Mem σ | CPU σ | JVM Heap σ | JVM Threads σ |
|---|---|---|---|---|
| HTTP | ±4.6 MiB | ±1.88% | ±0.4 MB | ±0 |
| SSE Emitter | ±2.9 MiB | ±1.59% | ±0.5 MB | ±8 |
| SSE Flux | ±3.3 MiB | ±2.36% | ±13.4 MB | ±2 |
| WebSocket | **±10.8 MiB** | ±0.52% | ±10.3 MB | **±32** |

- **HTTP**: 표준편차가 매우 작아 높은 재현성 (스레드 σ=0)
- **SSE Emitter**: 안정적 (Container Mem σ=±2.9)
- **SSE Flux**: Heap 변동 큼 (σ=±13.4 MB) — GC 타이밍 의존
- **WebSocket**: Container Mem(±10.8)과 Threads(±32) 변동이 큼 — WebSocket I/O 스레드 풀 크기가 연결 타이밍에 따라 가변적

### idle vs active WebSocket 비교

| 상태 | Container Mem 증가 | JVM Heap 증가 | 스레드 증가 |
|---|---|---|---|
| **idle** (연결만 유지) | +6.8 MiB | +5.2 MB | +0 |
| **active** (1초 간격 전송) | **+80.4 MiB** | **+34.9 MB** | **+92** |
| **차이** | **12배** | **7배** | **+92** |

> WebSocket의 비용은 연결 수가 아니라 **메시지 전송 빈도**에 크게 의존한다. idle 연결만으로 평가하면 실제 운영 환경의 부하를 과소평가하게 된다.

---

## 부록: 재현 방법

```bash
# 1. 컨테이너 시작 (512MB / 1 CPU 제한)
docker-compose up -d

# 2. 서버 준비 확인
curl localhost:8080/actuator/health

# 3. 격리 테스트 (프로토콜마다 컨테이너 재시작)
# 각 프로토콜마다:
docker-compose restart app
# 서버 준비 대기
for i in $(seq 1 30); do curl -s localhost:8080/actuator/health | grep -q UP && break; sleep 2; done
# 워밍업
for i in $(seq 1 20); do curl -s localhost:8080/api/hello > /dev/null & done; wait

# Baseline
curl -s localhost:8080/actuator/metrics/jvm.memory.used | python3 -m json.tool
curl -s localhost:8080/actuator/metrics/jvm.threads.live | python3 -m json.tool

# 부하 생성 (택 1)
# HTTP
for i in $(seq 1 200); do curl -s localhost:8080/api/hello/slow > /dev/null & done
# SSE Emitter
for i in $(seq 1 200); do curl -s -N localhost:8080/api/sse/stream > /dev/null & done
# SSE Flux
for i in $(seq 1 200); do curl -s -N localhost:8080/api/sse/flux > /dev/null & done
# WebSocket (Python)
python3 -c "
import asyncio, websockets
async def hold(url, dur):
    async with websockets.connect(url) as ws:
        await asyncio.sleep(dur)
async def main():
    await asyncio.gather(*[hold('ws://localhost:8080/ws/benchmark', 15) for _ in range(200)])
asyncio.run(main())
" &

# 4초 후 측정
sleep 4
docker stats practice1-app --no-stream
curl -s localhost:8080/actuator/metrics/jvm.memory.used | python3 -m json.tool
curl -s localhost:8080/actuator/metrics/jvm.threads.live | python3 -m json.tool

# 4. 정리
docker-compose down
```
