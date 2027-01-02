package com.sprint.mopl.notification.application;

import com.sprint.mopl.notification.application.provided.sse.SseEventType;
import com.sprint.mopl.notification.application.provided.sse.SseSendUseCase;
import com.sprint.mopl.notification.application.provided.sse.SseSubscribeUseCase;
import java.io.IOException;
import java.time.Duration;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Slf4j
@Service
@RequiredArgsConstructor
public class SseService implements SseSubscribeUseCase, SseSendUseCase {

    // 프론트는 45초간 받은 데이터가 없으면 스스로 끊고 다시 연결하는데, 서버는 끊긴 것을 바로 알 수 없음
    // 하트비트([알림04])가 생기기 전까지는 죽은 연결이 쌓이지 않도록 짧게 유지
    private static final long TIMEOUT_MILLIS = Duration.ofMinutes(1).toMillis();
    private static final String CONNECT_EVENT_NAME = "connect";

    private final SseEmitterRepository sseEmitterRepository;

    @Override
    public SseEmitter subscribe(UUID userId) {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MILLIS);
        sseEmitterRepository.save(userId, emitter);
        // 아무것도 보내지 않은 채 만료되면 503이 나가므로 연결 직후 더미 이벤트를 하나 보냄
        // id를 넣으면 프론트가 마지막 수신 ID로 기억해 유실 재전송([알림05])이 꼬이므로 넣지 않음
        sendTo(userId, emitter, SseEmitter.event().name(CONNECT_EVENT_NAME).data("connected"));
        return emitter;
    }

    @Override
    public void unsubscribe(UUID userId, SseEmitter emitter) {
        sseEmitterRepository.delete(userId, emitter);
    }

    @Override
    public void send(UUID receiverId, SseEventType type, UUID eventId, Object data) {
        for (SseEmitter emitter : sseEmitterRepository.findAllByUserId(receiverId)) {
            sendTo(
                    receiverId,
                    emitter,
                    SseEmitter.event()
                            .id(eventId.toString())
                            .name(type.getEventName())
                            .data(data, MediaType.APPLICATION_JSON));
        }
    }

    // 서버가 요청이 끝나기를 기다렸다가 종료하는데 SSE는 끝나지 않는 요청이라, 먼저 닫아 배포가 늦어지지 않게 함
    @EventListener(ContextClosedEvent.class)
    public void closeAll() {
        sseEmitterRepository.findAll().forEach(SseEmitter::complete);
    }

    // 한 연결의 실패가 다른 탭이나 알림 저장에 영향을 주지 않도록 예외를 밖으로 던지지 않음
    private void sendTo(UUID userId, SseEmitter emitter, SseEmitter.SseEventBuilder event) {
        try {
            emitter.send(event);
        } catch (IOException | IllegalStateException e) {
            // 브라우저를 닫는 등 이미 끊긴 연결 — 흔한 일이라 DEBUG로만 남김
            sseEmitterRepository.delete(userId, emitter);
            log.debug("[SSE] 끊긴 연결 정리: userId={}, 원인={}", userId, e.getMessage());
        } catch (RuntimeException e) {
            sseEmitterRepository.delete(userId, emitter);
            emitter.complete();
            log.error("[SSE] 전송 실패: userId={}", userId, e);
        }
    }
}
