package com.sprint.mopl.content.adapter.web.dto.request;

import java.util.List;

public record ContentUpdateRequest(
        String title, // 콘텐츠 제목
        String description, // 콘텐츠 설명
        List<String> tags) {} // 콘텐츠 태그 목록
