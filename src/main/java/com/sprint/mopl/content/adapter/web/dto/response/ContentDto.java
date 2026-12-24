package com.sprint.mopl.content.adapter.web.dto.response;

import com.sprint.mopl.content.domain.Content;
import com.sprint.mopl.global.type.ContentType;
import java.util.List;
import java.util.UUID;

public record ContentDto(
        UUID id, // 콘텐츠 ID
        ContentType type, // 콘텐츠 타입
        String title, // 콘텐츠 제목
        String description, // 콘텐츠 설명
        String thumbnailUrl, // 썸네일 이미지 URL
        List<String> tags, // 콘텐츠 태그 목록
        double averageRating, // 평균 평점
        int reviewCount, // 리뷰 개수
        long watcherCount // 시청자 수
        ) {

    public static ContentDto from(Content content) {
        return new ContentDto(
                content.getId(),
                content.getType(),
                content.getTitle(),
                content.getDescription(),
                content.getThumbnailUrl(),
                List.copyOf(content.getTags()),
                content.getAverageRating(),
                content.getReviewCount(),
                content.getWatcherCount());
    }
}
