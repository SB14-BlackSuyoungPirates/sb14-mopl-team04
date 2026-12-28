package com.sprint.mopl.content.adapter.web.dto.request;

import com.sprint.mopl.global.type.ContentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record ContentCreateRequest(
        @NotNull ContentType type, // 콘텐츠 타입
        @NotBlank @Size(max = 255) String title, // 콘텐츠 제목
        @NotBlank String description, // 콘텐츠 설명
        @NotNull List<@NotBlank @Size(max = 50) String> tags) {} // 콘텐츠 태그 목록
