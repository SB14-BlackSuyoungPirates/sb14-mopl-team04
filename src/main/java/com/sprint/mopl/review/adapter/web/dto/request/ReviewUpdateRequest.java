package com.sprint.mopl.review.adapter.web.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;

public record ReviewUpdateRequest(
        String text, // 리뷰 내용
        @DecimalMin("0.0") @DecimalMax("5.0") Double rating) {} // 평점 (0.0 ~ 5.0)
