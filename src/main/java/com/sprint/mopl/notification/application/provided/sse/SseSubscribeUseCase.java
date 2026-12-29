package com.sprint.mopl.notification.application.provided.sse;

import java.util.UUID;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

public interface SseSubscribeUseCase {

    SseEmitter subscribe(UUID userId);
}
