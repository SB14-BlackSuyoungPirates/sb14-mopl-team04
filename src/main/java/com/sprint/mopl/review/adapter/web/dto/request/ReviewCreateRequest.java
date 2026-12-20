package com.sprint.mopl.review.adapter.web.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record ReviewCreateRequest(
        @NotNull UUID contentId, // 콘텐츠 ID
        @NotBlank String text, // 리뷰 내용
        @NotNull @DecimalMin("0.0") @DecimalMax("5.0") Double rating) {} // 평점 (0.0 ~ 5.0)
