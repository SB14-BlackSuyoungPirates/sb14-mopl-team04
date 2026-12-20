package com.sprint.mopl.content.adapter.web.dto.request;

import com.sprint.mopl.global.type.ContentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record ContentCreateRequest(
        @NotNull ContentType type, // 콘텐츠 타입
        @NotBlank String title, // 콘텐츠 제목
        @NotBlank String description, // 콘텐츠 설명
        @NotNull List<String> tags) {} // 콘텐츠 태그 목록
