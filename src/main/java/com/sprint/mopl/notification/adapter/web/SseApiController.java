package com.sprint.mopl.notification.adapter.web;

import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.global.exception.errortype.CommonErrorType;
import com.sprint.mopl.global.security.LoginUser;
import com.sprint.mopl.notification.application.provided.sse.SseSubscribeUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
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
    public ResponseEntity<SseEmitter> subscribe(@AuthenticationPrincipal LoginUser loginUser) {
        if (loginUser == null) {
            throw new MoplException(CommonErrorType.UNAUTHORIZED);
        }
        return ResponseEntity.ok()
                .header(NGINX_BUFFERING_HEADER, "no")
                .body(sseSubscribeUseCase.subscribe(loginUser.id()));
    }
}
