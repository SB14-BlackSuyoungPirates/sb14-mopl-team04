package com.sprint.mopl.content.adapter.web;

import com.sprint.mopl.content.adapter.web.dto.request.ContentCreateRequest;
import com.sprint.mopl.content.adapter.web.dto.request.ContentSearchRequest;
import com.sprint.mopl.content.adapter.web.dto.response.ContentDto;
import com.sprint.mopl.content.application.provided.ContentUseCase;
import com.sprint.mopl.global.dto.CursorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@Tag(name = "콘텐츠 관리")
@RequiredArgsConstructor
@RequestMapping("/api/contents")
public class ContentController {

    private final ContentUseCase contentUseCase;

    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "[어드민] 콘텐츠 생성")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "성공"),
        @ApiResponse(responseCode = "400", description = "잘못된 요청"),
        @ApiResponse(responseCode = "401", description = "인증 오류"),
        @ApiResponse(responseCode = "403", description = "권한 오류")
    })
    public ContentDto create(
            @RequestPart("request") @Valid ContentCreateRequest request,
            @RequestPart(value = "thumbnail", required = false) MultipartFile thumbnail) {

        return contentUseCase.create(request, thumbnail);
    }

    @GetMapping("/{contentId}")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "콘텐츠 단건 조회")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "성공"),
        @ApiResponse(responseCode = "404", description = "콘텐츠 없음")
    })
    public ContentDto find(@PathVariable UUID contentId) {

        return contentUseCase.find(contentId);
    }

    @GetMapping
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "콘텐츠 목록 조회 (커서 페이지네이션)")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "성공"),
        @ApiResponse(responseCode = "400", description = "잘못된 요청"),
        @ApiResponse(responseCode = "401", description = "인증 오류"),
        @ApiResponse(responseCode = "500", description = "서버 오류")
    })
    public CursorResponse<ContentDto> findAll(
            @ParameterObject @Valid ContentSearchRequest request) {

        return contentUseCase.findAll(request);
    }
}
