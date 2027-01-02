package com.sprint.mopl.notification.application;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

// 이 서버에 붙어 있는 SSE 연결 보관소 (연결 객체는 다른 서버와 공유할 수 없어 메모리에 둠)
// 탭·기기를 여러 개 열 수 있으므로 사용자 한 명이 연결을 여러 개 가질 수 있음
@Component
public class SseEmitterRepository {

    private final Map<UUID, Set<SseEmitter>> emittersByUser = new ConcurrentHashMap<>();

    // 연결이 어떤 이유로 끝나든 목록에서 빠지도록 정리 콜백까지 함께 등록
    public void save(UUID userId, SseEmitter emitter) {
        emitter.onCompletion(() -> delete(userId, emitter));
        emitter.onError(e -> delete(userId, emitter));
        emitter.onTimeout(() -> {
            delete(userId, emitter);
            emitter.complete();
        });
        emittersByUser.compute(
                userId,
                (id, emitters) -> {
                    Set<SseEmitter> target =
                            emitters != null ? emitters : ConcurrentHashMap.newKeySet();
                    target.add(emitter);
                    return target;
                });
    }

    // 마지막 연결이 끊긴 사용자는 키까지 지워 메모리에 남지 않게 함
    public void delete(UUID userId, SseEmitter emitter) {
        emittersByUser.computeIfPresent(
                userId,
                (id, emitters) -> {
                    emitters.remove(emitter);
                    return emitters.isEmpty() ? null : emitters;
                });
    }

    public List<SseEmitter> findAllByUserId(UUID userId) {
        return List.copyOf(emittersByUser.getOrDefault(userId, Set.of()));
    }

    public List<SseEmitter> findAll() {
        return emittersByUser.values().stream().flatMap(Set::stream).toList();
    }
}
