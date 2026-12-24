package com.sprint.mopl.content.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.sprint.mopl.global.type.ContentType;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ContentTest {

    @Nested
    @DisplayName("어드민 수동 등록 (createManual)")
    class CreateManual {

        @Test
        @DisplayName("입력한 타입·제목·설명·썸네일 URL·태그로 콘텐츠를 만든다")
        void createsContentWithGivenValues() {
            Content content =
                    Content.createManual(
                            ContentType.movie,
                            "인셉션",
                            "꿈속의 꿈",
                            "https://cdn.example.com/contents/poster.png",
                            Set.of("SF", "스릴러"));

            assertThat(content.getType()).isEqualTo(ContentType.movie);
            assertThat(content.getTitle()).isEqualTo("인셉션");
            assertThat(content.getDescription()).isEqualTo("꿈속의 꿈");
            assertThat(content.getThumbnailUrl())
                    .isEqualTo("https://cdn.example.com/contents/poster.png");
            assertThat(content.getTags()).containsExactlyInAnyOrder("SF", "스릴러");
        }

        @Test
        @DisplayName("평점·리뷰 수·시청자 수는 0으로 시작한다")
        void startsWithZeroStatistics() {
            Content content = manualContent(Set.of("SF"));

            assertThat(content.getAverageRating()).isZero();
            assertThat(content.getReviewCount()).isZero();
            assertThat(content.getWatcherCount()).isZero();
        }

        @Test
        @DisplayName("출처는 MANUAL이고 외부 ID는 없다 — 외부 수집 콘텐츠와 유니크 제약이 겹치지 않아야 한다")
        void marksSourceAsManualWithoutExternalId() {
            Content content = manualContent(Set.of("SF"));

            assertThat(content.getExternalSource()).isEqualTo(ContentSource.MANUAL.name());
            assertThat(content.getExternalId()).isNull();
        }

        @Test
        @DisplayName("태그가 null이어도 빈 태그 목록으로 만들어진다")
        void treatsNullTagsAsEmpty() {
            Content content = manualContent(null);

            assertThat(content.getTags()).isEmpty();
        }

        @Test
        @DisplayName("넘겨준 태그 Set을 나중에 바꿔도 콘텐츠의 태그는 변하지 않는다")
        void copiesTagsDefensively() {
            Set<String> tags = new HashSet<>(Set.of("SF"));
            Content content = manualContent(tags);

            tags.add("나중에 추가한 태그");

            assertThat(content.getTags()).containsExactly("SF");
        }

        @Test
        @DisplayName("삭제 표시 없이 만들어진다")
        void isNotDeletedInitially() {
            Content content = manualContent(Set.of("SF"));

            assertThat(content.isDeleted()).isFalse();
        }
    }

    @Nested
    @DisplayName("외부 수집 등록 (create)")
    class CreateFromExternal {

        @Test
        @DisplayName("넘겨준 출처와 외부 ID를 그대로 보관한다 — 재수집 시 중복 판별 기준")
        void keepsExternalSourceAndId() {
            Content content =
                    Content.create(
                            ContentType.movie,
                            "인셉션",
                            "꿈속의 꿈",
                            "https://image.tmdb.org/t/p/w500/poster.jpg",
                            Set.of("SF"),
                            ContentSource.TMDB.name(),
                            "27205");

            assertThat(content.getExternalSource()).isEqualTo(ContentSource.TMDB.name());
            assertThat(content.getExternalId()).isEqualTo("27205");
        }
    }

    private static Content manualContent(Set<String> tags) {
        return Content.createManual(ContentType.movie, "인셉션", "꿈속의 꿈", "", tags);
    }
}
