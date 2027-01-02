package com.sprint.mopl.notification.adapter.web;

import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.global.exception.errortype.CommonErrorType;
import com.sprint.mopl.global.security.LoginUser;
import com.sprint.mopl.notification.application.provided.sse.SseSubscribeUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.async.DeferredResult;
import org.springframework.web.context.request.async.DeferredResultProcessingInterceptor;
import org.springframework.web.context.request.async.WebAsyncUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Tag(name = "SSE", description = "실시간 알림·DM 수신 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/sse")
public class SseApiController {

    // Nginx가 응답을 모아 두지 않고 바로 전달하게 하는 헤더 (없으면 알림이 늦게 도착함)
    private static final String NGINX_BUFFERING_HEADER = "X-Accel-Buffering";

    private final SseSubscribeUseCase sseSubscribeUseCase;

    @Operation(
            summary = "SSE 연결",
            description = "연결을 유지하며 알림(notifications)과 비활성 대화의 DM(direct-messages) 이벤트를 받습니다.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "연결 성공"),
        @ApiResponse(responseCode = "401", description = "인증 필요")
    })
    @GetMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> subscribe(
            @AuthenticationPrincipal LoginUser loginUser,
            @Parameter(hidden = true) HttpServletRequest request) {
        if (loginUser == null) {
            throw new MoplException(CommonErrorType.UNAUTHORIZED);
        }
        SseEmitter emitter = sseSubscribeUseCase.subscribe(loginUser.id());
        cleanUpWhenRequestEnds(request, loginUser.id(), emitter);
        return ResponseEntity.ok().header(NGINX_BUFFERING_HEADER, "no").body(emitter);
    }

    // 첫 이벤트는 이 메서드가 반환된 뒤에 전송되는데, 그때 실패하면 스프링이 SseEmitter의 정리 콜백을 등록하지 않아
    // 끊긴 연결이 저장소에 계속 남음. 그래서 요청 쪽 콜백으로도 정리함
    // - postProcess: 전송 실패처럼 비동기 처리 결과가 정해졌을 때 (이때 afterCompletion은 안 불릴 수 있음)
    // - afterCompletion: 만료·정상 종료로 요청이 끝났을 때
    private void cleanUpWhenRequestEnds(
            HttpServletRequest request, UUID userId, SseEmitter emitter) {
        WebAsyncUtils.getAsyncManager(request)
                .registerDeferredResultInterceptor(
                        emitter,
                        new DeferredResultProcessingInterceptor() {
                            @Override // ← 추가
                            public <T> void postProcess(
                                    NativeWebRequest webRequest,
                                    DeferredResult<T> result,
                                    Object concurrentResult) {
                                sseSubscribeUseCase.unsubscribe(userId, emitter);
                            }

                            @Override
                            public <T> void afterCompletion(
                                    NativeWebRequest webRequest, DeferredResult<T> result) {
                                sseSubscribeUseCase.unsubscribe(userId, emitter);
                            }
                        });
    }
}
