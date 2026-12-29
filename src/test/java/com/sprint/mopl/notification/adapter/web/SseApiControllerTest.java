package com.sprint.mopl.notification.adapter.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sprint.mopl.global.security.LoginUser;
import com.sprint.mopl.global.type.Role;
import com.sprint.mopl.notification.application.provided.sse.SseSubscribeUseCase;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.async.AsyncWebRequest;
import org.springframework.web.context.request.async.DeferredResult;
import org.springframework.web.context.request.async.WebAsyncManager;
import org.springframework.web.context.request.async.WebAsyncUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

class SseApiControllerTest {

    private final SseSubscribeUseCase sseSubscribeUseCase = mock(SseSubscribeUseCase.class);
    private final SseApiController controller = new SseApiController(sseSubscribeUseCase);

    @Test
    @DisplayName("첫 이벤트 전송에 실패해 SseEmitter 콜백이 없어도, 요청이 끝나면 그 연결을 정리한다")
    void cleansUpWhenRequestEndsWithoutEmitterCallback() throws Exception {
        LoginUser loginUser = new LoginUser(UUID.randomUUID(), "woody@mopl.io", Role.USER);
        SseEmitter emitter = new SseEmitter();
        when(sseSubscribeUseCase.subscribe(loginUser.id())).thenReturn(emitter);
        MockHttpServletRequest request = new MockHttpServletRequest();

        assertThat(controller.subscribe(loginUser, request).getBody()).isSameAs(emitter);
        Runnable requestEnd = startAsync(request);
        verify(sseSubscribeUseCase, never()).unsubscribe(any(), any());

        requestEnd.run();

        verify(sseSubscribeUseCase).unsubscribe(loginUser.id(), emitter);
    }

    // SseEmitter를 초기화하지 않고 비동기 요청만 시작해 "콜백이 등록되지 않은 상태"를 만듦
    private static Runnable startAsync(MockHttpServletRequest request) throws Exception {
        AsyncWebRequest asyncWebRequest = mock(AsyncWebRequest.class);
        when(asyncWebRequest.getNativeRequest(HttpServletRequest.class)).thenReturn(request);
        WebAsyncManager asyncManager = WebAsyncUtils.getAsyncManager(request);
        asyncManager.setAsyncWebRequest(asyncWebRequest);
        asyncManager.startDeferredResultProcessing(new DeferredResult<>());

        ArgumentCaptor<Runnable> completionHandler = ArgumentCaptor.forClass(Runnable.class);
        verify(asyncWebRequest, atLeastOnce()).addCompletionHandler(completionHandler.capture());
        return () -> completionHandler.getAllValues().forEach(Runnable::run);
    }
}
