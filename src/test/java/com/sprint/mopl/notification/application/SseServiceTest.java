package com.sprint.mopl.notification.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.sprint.mopl.notification.application.provided.sse.SseEventType;
import java.io.IOException;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter.SseEventBuilder;

class SseServiceTest {

    private static final UUID WOODY = UUID.randomUUID();
    private static final UUID BUZZ = UUID.randomUUID();

    private final SseEmitterRepository repository = new SseEmitterRepository();
    private final SseService service = new SseService(repository);

    @Test
    @DisplayName("연결하면 저장소에 보관되고, 같은 사용자가 여러 번 연결할 수 있다")
    void keepsMultipleConnections() {
        SseEmitter firstTab = service.subscribe(WOODY);
        SseEmitter secondTab = service.subscribe(WOODY);

        assertThat(repository.findAllByUserId(WOODY))
                .containsExactlyInAnyOrder(firstTab, secondTab);
        assertThat(repository.findAllByUserId(BUZZ)).isEmpty();
    }

    @Test
    @DisplayName("수신자의 모든 연결에 보내고 다른 사용자에게는 보내지 않는다")
    void sendsOnlyToReceiver() throws IOException {
        SseEmitter firstTab = connect(WOODY);
        SseEmitter secondTab = connect(WOODY);
        SseEmitter others = connect(BUZZ);

        send(WOODY);

        verify(firstTab).send(any(SseEventBuilder.class));
        verify(secondTab).send(any(SseEventBuilder.class));
        verify(others, never()).send(any(SseEventBuilder.class));
    }

    @Test
    @DisplayName("연결 중이 아닌 사용자에게 보내도 예외가 나지 않는다")
    void ignoresOfflineReceiver() {
        assertThatCode(() -> send(WOODY)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("끊긴 연결은 정리하고 나머지 연결에는 계속 보낸다")
    void removesBrokenConnection() throws IOException {
        SseEmitter broken = connect(WOODY);
        SseEmitter alive = connect(WOODY);
        doThrow(new IOException("Broken pipe")).when(broken).send(any(SseEventBuilder.class));

        assertThatCode(() -> send(WOODY)).doesNotThrowAnyException();

        verify(alive).send(any(SseEventBuilder.class));
        assertThat(repository.findAllByUserId(WOODY)).containsExactly(alive);
    }

    @Test
    @DisplayName("예상하지 못한 오류가 나면 그 연결을 닫고 예외는 밖으로 던지지 않는다")
    void closesConnectionOnUnexpectedError() throws IOException {
        SseEmitter emitter = connect(WOODY);
        doThrow(new IllegalArgumentException("변환 실패"))
                .when(emitter)
                .send(any(SseEventBuilder.class));

        assertThatCode(() -> send(WOODY)).doesNotThrowAnyException();

        verify(emitter).complete();
        assertThat(repository.findAllByUserId(WOODY)).isEmpty();
    }

    @Test
    @DisplayName("연결이 종료되면 저장소에서 제거된다")
    void removesOnCompletion() {
        SseEmitter emitter = connect(WOODY);
        ArgumentCaptor<Runnable> callback = ArgumentCaptor.forClass(Runnable.class);
        verify(emitter).onCompletion(callback.capture());

        callback.getValue().run();

        assertThat(repository.findAll()).isEmpty();
    }

    @Test
    @DisplayName("연결 시간이 만료되면 저장소에서 제거하고 연결을 닫는다")
    void closesOnTimeout() {
        SseEmitter emitter = connect(WOODY);
        ArgumentCaptor<Runnable> callback = ArgumentCaptor.forClass(Runnable.class);
        verify(emitter).onTimeout(callback.capture());

        callback.getValue().run();

        verify(emitter).complete();
        assertThat(repository.findAll()).isEmpty();
    }

    @Test
    @DisplayName("연결에 오류가 나면 저장소에서 제거된다")
    void removesOnError() {
        SseEmitter emitter = connect(WOODY);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Consumer<Throwable>> callback = ArgumentCaptor.forClass(Consumer.class);
        verify(emitter).onError(callback.capture());

        callback.getValue().accept(new IOException("Broken pipe"));

        assertThat(repository.findAll()).isEmpty();
    }

    @Test
    @DisplayName("서버가 종료될 때 모든 연결을 닫는다")
    void closesAllOnShutdown() {
        SseEmitter woodyEmitter = connect(WOODY);
        SseEmitter buzzEmitter = connect(BUZZ);

        service.closeAll();

        verify(woodyEmitter).complete();
        verify(buzzEmitter).complete();
    }

    private SseEmitter connect(UUID userId) {
        SseEmitter emitter = mock(SseEmitter.class);
        repository.save(userId, emitter);
        return emitter;
    }

    private void send(UUID receiverId) {
        service.send(receiverId, SseEventType.NOTIFICATIONS, UUID.randomUUID(), "data");
    }
}
