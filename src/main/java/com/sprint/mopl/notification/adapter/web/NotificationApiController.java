package com.sprint.mopl.notification.adapter.web;

import com.sprint.mopl.global.dto.CursorResponse;
import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.global.exception.errortype.CommonErrorType;
import com.sprint.mopl.global.security.LoginUser;
import com.sprint.mopl.notification.adapter.web.dto.request.NotificationListRequest;
import com.sprint.mopl.notification.adapter.web.dto.response.NotificationDto;
import com.sprint.mopl.notification.application.provided.command.NotificationCommandUseCase;
import com.sprint.mopl.notification.application.provided.query.NotificationQueryUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "알림", description = "알림 목록 조회 및 읽음 처리 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/notifications")
public class NotificationApiController {

    private final NotificationQueryUseCase notificationQueryUseCase;
    private final NotificationCommandUseCase notificationCommandUseCase;

    @Operation(summary = "알림 목록 조회", description = "로그인한 사용자의 알림을 커서 페이지네이션으로 조회합니다.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "조회 성공"),
        @ApiResponse(responseCode = "400", description = "잘못된 요청 (파라미터·커서 오류)"),
        @ApiResponse(responseCode = "401", description = "인증 필요")
    })
    @GetMapping
    public ResponseEntity<CursorResponse<NotificationDto>> getList(
            @AuthenticationPrincipal LoginUser loginUser,
            @Valid @ParameterObject @ModelAttribute NotificationListRequest request) {
        return ResponseEntity.ok(
                notificationQueryUseCase.getList(requireLoginUserId(loginUser), request));
    }

    @Operation(summary = "알림 읽음 처리", description = "확인한 알림을 읽음 처리해 목록에서 제외합니다.")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "읽음 처리 성공"),
        @ApiResponse(responseCode = "401", description = "인증 필요"),
        @ApiResponse(responseCode = "403", description = "본인의 알림이 아님"),
        @ApiResponse(responseCode = "404", description = "알림을 찾을 수 없음")
    })
    @DeleteMapping("/{notificationId}")
    public ResponseEntity<Void> read(
            @AuthenticationPrincipal LoginUser loginUser,
            @Parameter(description = "알림 ID") @PathVariable UUID notificationId) {
        notificationCommandUseCase.read(requireLoginUserId(loginUser), notificationId);
        return ResponseEntity.noContent().build();
    }

    private UUID requireLoginUserId(LoginUser loginUser) {
        if (loginUser == null) {
            throw new MoplException(CommonErrorType.UNAUTHORIZED);
        }
        return loginUser.id();
    }
}
