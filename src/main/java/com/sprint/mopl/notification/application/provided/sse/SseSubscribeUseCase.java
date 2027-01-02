package com.sprint.mopl.notification.application.provided.sse;

import java.util.UUID;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

public interface SseSubscribeUseCase {

    SseEmitter subscribe(UUID userId);

    // 해당 연결만 정리 (같은 사용자의 다른 탭 연결은 유지)
    void unsubscribe(UUID userId, SseEmitter emitter);
}
