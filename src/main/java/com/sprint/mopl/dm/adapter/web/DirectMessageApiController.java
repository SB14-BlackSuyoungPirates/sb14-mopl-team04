package com.sprint.mopl.dm.adapter.web;

import com.sprint.mopl.dm.adapter.web.dto.request.DirectMessageListRequest;
import com.sprint.mopl.dm.adapter.web.dto.response.DirectMessageDto;
import com.sprint.mopl.dm.application.provided.command.DirectMessageCommandUseCase;
import com.sprint.mopl.dm.application.provided.query.DirectMessageQueryUseCase;
import com.sprint.mopl.global.dto.CursorResponse;
import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.global.exception.errortype.CommonErrorType;
import com.sprint.mopl.global.security.LoginUser;
import com.sprint.mopl.global.type.SortDirection;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "DM 메시지", description = "1:1 대화방 DM 목록 조회 및 읽음 처리 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/conversations/{conversationId}/direct-messages")
public class DirectMessageApiController {

    private final DirectMessageQueryUseCase directMessageQueryUseCase;
    private final DirectMessageCommandUseCase directMessageCommandUseCase;

    @GetMapping
    @Operation(summary = "DM 목록 조회", description = "대화방의 DM 메시지 이력을 커서 페이지네이션으로 조회합니다.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "조회 성공"),
        @ApiResponse(responseCode = "400", description = "잘못된 커서, 정렬 기준 또는 필수 파라미터 누락"),
        @ApiResponse(responseCode = "401", description = "인증 필요"),
        @ApiResponse(responseCode = "403", description = "대화방 참여자가 아님"),
        @ApiResponse(responseCode = "404", description = "대화방을 찾을 수 없음")
    })
    public ResponseEntity<CursorResponse<DirectMessageDto>> getMessages(
            @AuthenticationPrincipal LoginUser loginUser,
            @PathVariable UUID conversationId,
            @RequestParam(required = false) String cursor,
            @RequestParam(required = false) UUID idAfter,
            @RequestParam @Min(1) @Max(100) int limit,
            @RequestParam @NotBlank String sortBy,
            @RequestParam SortDirection sortDirection) {
        DirectMessageListRequest request =
                new DirectMessageListRequest(cursor, idAfter, limit, sortBy, sortDirection);
        CursorResponse<DirectMessageDto> response =
                directMessageQueryUseCase.getMessages(
                        requireLoginUserId(loginUser), conversationId, request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{directMessageId}/read")
    @Operation(
            summary = "DM 읽음 처리",
            description =
                    "요청한 메시지 시각 이전의 상대방 미읽음 DM을 일괄 읽음 처리합니다. 본인 발신 메시지 ID로 호출해도 200 OK를 반환합니다.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "읽음 처리 성공"),
        @ApiResponse(responseCode = "401", description = "인증 필요"),
        @ApiResponse(responseCode = "403", description = "대화방 참여자가 아님"),
        @ApiResponse(responseCode = "404", description = "대화방 또는 메시지를 찾을 수 없음")
    })
    public ResponseEntity<Void> markAsRead(
            @AuthenticationPrincipal LoginUser loginUser,
            @PathVariable UUID conversationId,
            @PathVariable UUID directMessageId) {
        directMessageCommandUseCase.markAsRead(
                requireLoginUserId(loginUser), conversationId, directMessageId);
        return ResponseEntity.ok().build();
    }

    private UUID requireLoginUserId(LoginUser loginUser) {
        if (loginUser == null) {
            throw new MoplException(CommonErrorType.UNAUTHORIZED);
        }
        return loginUser.id();
    }
}
