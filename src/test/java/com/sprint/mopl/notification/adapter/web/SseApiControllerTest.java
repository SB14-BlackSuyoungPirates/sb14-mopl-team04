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
import java.io.IOException;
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

    private final LoginUser loginUser =
            new LoginUser(UUID.randomUUID(), "woody@mopl.io", Role.USER);
    private final SseEmitter emitter = new SseEmitter();
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final AsyncWebRequest asyncWebRequest = mock(AsyncWebRequest.class);

    @Test
    @DisplayName("첫 응답 전에 연결이 끊겨 postProcess만 예외와 함께 불려도 그 연결을 정리한다")
    void cleansUpWhenProcessingFails() throws Exception {
        DeferredResult<Object> result = subscribeAndStartAsync();
        verify(sseSubscribeUseCase, never()).unsubscribe(any(), any());

        // 요청 완료 콜백(afterCompletion)은 실행하지 않음
        result.setErrorResult(new IOException("Broken pipe"));

        verify(sseSubscribeUseCase).unsubscribe(loginUser.id(), emitter);
    }

    @Test
    @DisplayName("요청이 끝나 afterCompletion이 불리면 그 연결을 정리한다")
    void cleansUpWhenRequestEnds() throws Exception {
        subscribeAndStartAsync();
        verify(sseSubscribeUseCase, never()).unsubscribe(any(), any());

        ArgumentCaptor<Runnable> completionHandler = ArgumentCaptor.forClass(Runnable.class);
        verify(asyncWebRequest, atLeastOnce()).addCompletionHandler(completionHandler.capture());
        completionHandler.getAllValues().forEach(Runnable::run);

        verify(sseSubscribeUseCase).unsubscribe(loginUser.id(), emitter);
    }

    // SseEmitter를 초기화하지 않고 비동기 요청만 시작해, 스프링이 정리 콜백을 등록하지 못한 상태를 만듦
    private DeferredResult<Object> subscribeAndStartAsync() throws Exception {
        when(sseSubscribeUseCase.subscribe(loginUser.id())).thenReturn(emitter);
        when(asyncWebRequest.getNativeRequest(HttpServletRequest.class)).thenReturn(request);
        assertThat(controller.subscribe(loginUser, request).getBody()).isSameAs(emitter);

        DeferredResult<Object> result = new DeferredResult<>();
        WebAsyncManager asyncManager = WebAsyncUtils.getAsyncManager(request);
        asyncManager.setAsyncWebRequest(asyncWebRequest);
        asyncManager.startDeferredResultProcessing(result);
        return result;
    }
}
