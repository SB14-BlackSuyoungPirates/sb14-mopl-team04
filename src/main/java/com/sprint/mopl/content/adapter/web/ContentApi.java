package com.sprint.mopl.content.adapter.web;

import com.sprint.mopl.content.adapter.web.dto.request.ContentCreateRequest;
import com.sprint.mopl.content.adapter.web.dto.response.ContentDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "콘텐츠 관리")
public interface ContentApi {

    @Operation(summary = "[어드민] 콘텐츠 생성")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "성공"),
        @ApiResponse(responseCode = "400", description = "잘못된 요청"),
        @ApiResponse(responseCode = "401", description = "인증 오류"),
        @ApiResponse(responseCode = "403", description = "권한 오류")
    })
    ContentDto create(ContentCreateRequest request, MultipartFile thumbnail);
}
