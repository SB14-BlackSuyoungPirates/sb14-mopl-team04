package com.sprint.mopl.playlist.adapter.web;

import com.sprint.mopl.global.dto.CursorResponse;
import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.global.exception.errortype.CommonErrorType;
import com.sprint.mopl.global.security.LoginUser;
import com.sprint.mopl.global.type.SortDirection;
import com.sprint.mopl.playlist.adapter.web.dto.request.PlaylistCreateRequest;
import com.sprint.mopl.playlist.adapter.web.dto.request.PlaylistListRequest;
import com.sprint.mopl.playlist.adapter.web.dto.request.PlaylistUpdateRequest;
import com.sprint.mopl.playlist.adapter.web.dto.response.PlaylistDto;
import com.sprint.mopl.playlist.application.provided.command.PlaylistCommandUseCase;
import com.sprint.mopl.playlist.application.provided.command.PlaylistContentCommandUseCase;
import com.sprint.mopl.playlist.application.provided.query.PlaylistQueryUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "플레이리스트", description = "플레이리스트 CRUD 및 조회 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/playlists")
public class PlaylistApiController {

    private final PlaylistCommandUseCase playlistCommandUseCase;
    private final PlaylistContentCommandUseCase playlistContentCommandUseCase;
    private final PlaylistQueryUseCase playlistQueryUseCase;

    @PostMapping
    @Operation(summary = "플레이리스트 생성", description = "새 플레이리스트를 생성하고 팔로워 알림 이벤트를 발행합니다.")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "생성 성공"),
        @ApiResponse(responseCode = "400", description = "잘못된 요청 (제목·설명 누락 또는 길이 초과)"),
        @ApiResponse(responseCode = "401", description = "인증 필요")
    })
    public ResponseEntity<PlaylistDto> createPlaylist(
            @AuthenticationPrincipal LoginUser loginUser,
            @Valid @RequestBody PlaylistCreateRequest request) {
        PlaylistDto created = playlistCommandUseCase.create(requireLoginUserId(loginUser), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/{playlistId}")
    @Operation(summary = "플레이리스트 수정", description = "소유자가 플레이리스트 제목 또는 설명을 수정합니다.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "수정 성공"),
        @ApiResponse(responseCode = "400", description = "잘못된 요청 (공백 또는 길이 초과)"),
        @ApiResponse(responseCode = "401", description = "인증 필요"),
        @ApiResponse(responseCode = "403", description = "플레이리스트 소유자가 아님"),
        @ApiResponse(responseCode = "404", description = "플레이리스트를 찾을 수 없음")
    })
    public ResponseEntity<PlaylistDto> updatePlaylist(
            @AuthenticationPrincipal LoginUser loginUser,
            @PathVariable UUID playlistId,
            @Valid @RequestBody PlaylistUpdateRequest request) {
        return ResponseEntity.ok(
                playlistCommandUseCase.update(requireLoginUserId(loginUser), playlistId, request));
    }

    @DeleteMapping("/{playlistId}")
    @Operation(summary = "플레이리스트 삭제", description = "소유자가 플레이리스트와 연관 구독·콘텐츠 매핑을 함께 삭제합니다.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "삭제 성공"),
        @ApiResponse(responseCode = "401", description = "인증 필요"),
        @ApiResponse(responseCode = "403", description = "플레이리스트 소유자가 아님"),
        @ApiResponse(responseCode = "404", description = "플레이리스트를 찾을 수 없음")
    })
    public ResponseEntity<Void> deletePlaylist(
            @AuthenticationPrincipal LoginUser loginUser, @PathVariable UUID playlistId) {
        playlistCommandUseCase.delete(requireLoginUserId(loginUser), playlistId);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{playlistId}/contents/{contentId}")
    @Operation(summary = "플레이리스트 콘텐츠 추가", description = "플레이리스트에 콘텐츠를 추가하고 구독자 알림 이벤트를 발행합니다.")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "추가 성공"),
        @ApiResponse(responseCode = "400", description = "이미 플레이리스트에 추가된 콘텐츠"),
        @ApiResponse(responseCode = "401", description = "인증 필요"),
        @ApiResponse(responseCode = "403", description = "플레이리스트 소유자가 아님"),
        @ApiResponse(responseCode = "404", description = "플레이리스트 또는 콘텐츠를 찾을 수 없음")
    })
    public ResponseEntity<Void> addContent(
            @AuthenticationPrincipal LoginUser loginUser,
            @PathVariable UUID playlistId,
            @PathVariable UUID contentId) {
        playlistContentCommandUseCase.addContent(
                requireLoginUserId(loginUser), playlistId, contentId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{playlistId}/contents/{contentId}")
    @Operation(summary = "플레이리스트 콘텐츠 삭제", description = "플레이리스트에서 특정 콘텐츠를 제거합니다.")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "삭제 성공"),
        @ApiResponse(responseCode = "401", description = "인증 필요"),
        @ApiResponse(responseCode = "403", description = "플레이리스트 소유자가 아님"),
        @ApiResponse(responseCode = "404", description = "플레이리스트 또는 연결된 콘텐츠를 찾을 수 없음")
    })
    public ResponseEntity<Void> removeContent(
            @AuthenticationPrincipal LoginUser loginUser,
            @PathVariable UUID playlistId,
            @PathVariable UUID contentId) {
        playlistContentCommandUseCase.removeContent(
                requireLoginUserId(loginUser), playlistId, contentId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{playlistId}")
    @Operation(summary = "플레이리스트 단건 조회", description = "플레이리스트 ID로 상세 정보와 포함된 콘텐츠 목록을 조회합니다.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "조회 성공"),
        @ApiResponse(responseCode = "401", description = "인증 필요"),
        @ApiResponse(responseCode = "404", description = "플레이리스트를 찾을 수 없음")
    })
    public ResponseEntity<PlaylistDto> getPlaylist(
            @AuthenticationPrincipal LoginUser loginUser, @PathVariable UUID playlistId) {
        return ResponseEntity.ok(
                playlistQueryUseCase.getPlaylist(requireLoginUserId(loginUser), playlistId));
    }

    @GetMapping
    @Operation(
            summary = "플레이리스트 목록 조회",
            description = "키워드·소유자·구독자 필터와 updatedAt/subscribeCount 커서 페이지네이션으로 플레이리스트 목록을 조회합니다.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "조회 성공"),
        @ApiResponse(responseCode = "400", description = "잘못된 커서, 정렬 기준 또는 필수 파라미터 누락"),
        @ApiResponse(responseCode = "401", description = "인증 필요")
    })
    public ResponseEntity<CursorResponse<PlaylistDto>> getPlaylists(
            @AuthenticationPrincipal LoginUser loginUser,
            @RequestParam(required = false) String keywordLike,
            @RequestParam(required = false) UUID ownerIdEqual,
            @RequestParam(required = false) UUID subscriberIdEqual,
            @RequestParam(required = false) String cursor,
            @RequestParam(required = false) UUID idAfter,
            @RequestParam @Min(1) @Max(100) int limit,
            @RequestParam @NotBlank String sortBy,
            @RequestParam SortDirection sortDirection) {
        PlaylistListRequest request =
                new PlaylistListRequest(
                        keywordLike,
                        ownerIdEqual,
                        subscriberIdEqual,
                        cursor,
                        idAfter,
                        limit,
                        sortBy,
                        sortDirection);
        return ResponseEntity.ok(
                playlistQueryUseCase.getPlaylists(requireLoginUserId(loginUser), request));
    }

    private UUID requireLoginUserId(LoginUser loginUser) {
        if (loginUser == null) {
            throw new MoplException(CommonErrorType.UNAUTHORIZED);
        }
        return loginUser.id();
    }
}
