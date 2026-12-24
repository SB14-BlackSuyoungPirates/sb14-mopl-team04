package com.sprint.mopl.dm.adapter.web;

import com.sprint.mopl.dm.adapter.web.dto.request.ConversationCreateRequest;
import com.sprint.mopl.dm.adapter.web.dto.response.ConversationDto;
import com.sprint.mopl.dm.application.provided.command.ConversationCommandUseCase;
import com.sprint.mopl.dm.application.provided.query.ConversationQueryUseCase;
import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.global.exception.errortype.CommonErrorType;
import com.sprint.mopl.global.security.LoginUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "DM 대화방", description = "1:1 대화방 생성 및 조회 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/conversations")
public class ConversationApiController {

    private final ConversationCommandUseCase conversationCommandUseCase;
    private final ConversationQueryUseCase conversationQueryUseCase;

    @Operation(summary = "1:1 대화방 생성", description = "상대방과의 1:1 대화방을 생성합니다. 이미 존재하면 기존 대화방을 반환합니다.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "대화방 생성 또는 기존 대화방 반환 성공"),
        @ApiResponse(responseCode = "400", description = "잘못된 요청 (자기 자신과의 대화 등)"),
        @ApiResponse(responseCode = "401", description = "인증 필요"),
        @ApiResponse(responseCode = "404", description = "대화 상대를 찾을 수 없음")
    })
    @PostMapping
    public ResponseEntity<ConversationDto> create(
            @AuthenticationPrincipal LoginUser loginUser,
            @Valid @RequestBody ConversationCreateRequest request) {
        ConversationDto response =
                conversationCommandUseCase.create(requireLoginUserId(loginUser), request);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "대화방 단건 조회", description = "대화방 ID로 1:1 대화방 정보를 조회합니다.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "조회 성공"),
        @ApiResponse(responseCode = "401", description = "인증 필요"),
        @ApiResponse(responseCode = "403", description = "대화방 참여자가 아님"),
        @ApiResponse(responseCode = "404", description = "대화방을 찾을 수 없음")
    })
    @GetMapping("/{conversationId}")
    public ResponseEntity<ConversationDto> getById(
            @AuthenticationPrincipal LoginUser loginUser,
            @Parameter(description = "대화방 ID") @PathVariable UUID conversationId) {
        ConversationDto response =
                conversationQueryUseCase.getById(requireLoginUserId(loginUser), conversationId);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "특정 사용자와의 대화방 조회", description = "특정 사용자와 이미 생성된 1:1 대화방을 조회합니다.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "조회 성공"),
        @ApiResponse(responseCode = "400", description = "잘못된 요청 (자기 자신 조회 등)"),
        @ApiResponse(responseCode = "401", description = "인증 필요"),
        @ApiResponse(responseCode = "404", description = "기존 대화방이 존재하지 않음")
    })
    @GetMapping("/with")
    public ResponseEntity<ConversationDto> getWithUser(
            @AuthenticationPrincipal LoginUser loginUser,
            @Parameter(description = "대화 상대 사용자 ID") @RequestParam UUID userId) {
        ConversationDto response =
                conversationQueryUseCase.getWithUser(requireLoginUserId(loginUser), userId);
        return ResponseEntity.ok(response);
    }

    private UUID requireLoginUserId(LoginUser loginUser) {
        if (loginUser == null) {
            throw new MoplException(CommonErrorType.UNAUTHORIZED);
        }
        return loginUser.id();
    }
}
