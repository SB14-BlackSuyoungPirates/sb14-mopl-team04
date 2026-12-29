package com.sprint.mopl.content.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;
import static org.springframework.transaction.support.TransactionSynchronization.STATUS_COMMITTED;
import static org.springframework.transaction.support.TransactionSynchronization.STATUS_ROLLED_BACK;

import com.sprint.mopl.content.adapter.persistence.ContentRepository;
import com.sprint.mopl.content.adapter.web.dto.request.ContentCreateRequest;
import com.sprint.mopl.content.adapter.web.dto.request.ContentSearchRequest;
import com.sprint.mopl.content.adapter.web.dto.response.ContentDto;
import com.sprint.mopl.content.adapter.web.dto.response.ContentSummary;
import com.sprint.mopl.content.application.required.ThumbnailStorage;
import com.sprint.mopl.content.domain.Content;
import com.sprint.mopl.content.domain.ContentSource;
import com.sprint.mopl.global.dto.CursorResponse;
import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.global.type.ContentType;
import com.sprint.mopl.global.type.SortDirection;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

@ExtendWith(MockitoExtension.class)
class ContentServiceTest {

    private static final String UPLOADED_URL =
            "https://test-bucket.s3.ap-northeast-2.amazonaws.com/contents/uploaded";

    @Mock private ContentRepository contentRepository;
    @Mock private ThumbnailStorage thumbnailStorage;

    @InjectMocks private ContentService contentService;

    // 단위 테스트에는 실제 트랜잭션이 없어서, 서비스가 롤백 콜백을 등록할 수 있도록 직접 열어 줌
    @BeforeEach
    void openTransactionSynchronization() {
        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void closeTransactionSynchronization() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    @Nested
    @DisplayName("콘텐츠 생성 — 썸네일 처리")
    class Thumbnail {

        @Test
        @DisplayName("썸네일 파트가 없으면(null) 업로드하지 않고 빈 URL로 저장한다")
        void savesEmptyUrlWhenThumbnailIsNull() {
            givenSaveReturnsSameContent();

            ContentDto result = contentService.create(request(List.of("SF")), null);

            then(thumbnailStorage).should(never()).upload(any());
            assertThat(savedContent().getThumbnailUrl()).isEmpty();
            assertThat(result.thumbnailUrl()).isEmpty();
        }

        @Test
        @DisplayName("썸네일 파트는 있지만 파일이 비어 있으면(0바이트) 업로드하지 않는다")
        void doesNotUploadEmptyFile() {
            givenSaveReturnsSameContent();
            MultipartFile emptyFile =
                    new MockMultipartFile("thumbnail", "", "application/octet-stream", new byte[0]);

            ContentDto result = contentService.create(request(List.of("SF")), emptyFile);

            then(thumbnailStorage).should(never()).upload(any());
            assertThat(result.thumbnailUrl()).isEmpty();
        }

        @Test
        @DisplayName("썸네일이 있으면 저장소에 올리고, 돌려받은 URL을 콘텐츠에 저장해 응답한다")
        void uploadsThumbnailAndStoresReturnedUrl() {
            givenSaveReturnsSameContent();
            MultipartFile thumbnail = pngFile();
            given(thumbnailStorage.upload(thumbnail)).willReturn(UPLOADED_URL);

            ContentDto result = contentService.create(request(List.of("SF")), thumbnail);

            assertThat(savedContent().getThumbnailUrl()).isEqualTo(UPLOADED_URL);
            assertThat(result.thumbnailUrl()).isEqualTo(UPLOADED_URL);
        }
    }

    @Nested
    @DisplayName("콘텐츠 생성 — 저장 내용과 응답")
    class SaveAndResponse {

        @Test
        @DisplayName("요청의 타입·제목·설명을 그대로 저장하고 응답한다")
        void savesAndReturnsRequestedFields() {
            givenSaveReturnsSameContent();

            ContentDto result = contentService.create(request(List.of("SF", "스릴러")), null);

            Content saved = savedContent();
            assertThat(saved.getType()).isEqualTo(ContentType.movie);
            assertThat(saved.getTitle()).isEqualTo("인셉션");
            assertThat(saved.getDescription()).isEqualTo("꿈속의 꿈");
            assertThat(result.type()).isEqualTo(ContentType.movie);
            assertThat(result.title()).isEqualTo("인셉션");
            assertThat(result.description()).isEqualTo("꿈속의 꿈");
            assertThat(result.tags()).containsExactlyInAnyOrder("SF", "스릴러");
        }

        @Test
        @DisplayName("어드민 직접 등록이므로 출처는 MANUAL, 외부 ID는 없이 저장한다")
        void savesAsManualSource() {
            givenSaveReturnsSameContent();

            contentService.create(request(List.of("SF")), null);

            Content saved = savedContent();
            assertThat(saved.getExternalSource()).isEqualTo(ContentSource.MANUAL.name());
            assertThat(saved.getExternalId()).isNull();
        }

        @Test
        @DisplayName("중복된 태그는 한 번만 저장한다 — tags 테이블 PK(content_id, name) 충돌 방지")
        void removesDuplicateTags() {
            givenSaveReturnsSameContent();

            ContentDto result = contentService.create(request(List.of("SF", "SF", "스릴러")), null);

            assertThat(savedContent().getTags()).containsExactlyInAnyOrder("SF", "스릴러");
            assertThat(result.tags()).containsExactlyInAnyOrder("SF", "스릴러");
        }

        @Test
        @DisplayName("새 콘텐츠의 평점·리뷰 수·시청자 수는 0으로 응답한다")
        void returnsZeroStatistics() {
            givenSaveReturnsSameContent();

            ContentDto result = contentService.create(request(List.of("SF")), null);

            assertThat(result.averageRating()).isZero();
            assertThat(result.reviewCount()).isZero();
            assertThat(result.watcherCount()).isZero();
        }
    }

    // save()는 커밋 때 실제로 실행되므로 try-catch가 아니라 트랜잭션 결과(롤백 여부)로 정리 여부를 판단한다
    @Nested
    @DisplayName("콘텐츠 생성 — 트랜잭션 결과에 따른 썸네일 정리")
    class ThumbnailCleanup {

        @Test
        @DisplayName("썸네일을 올리지 않았으면 지울 파일이 없으므로 롤백되어도 삭제하지 않는다")
        void doesNotDeleteWhenNothingWasUploaded() {
            givenSaveReturnsSameContent();

            contentService.create(request(List.of("SF")), null);
            completeTransaction(STATUS_ROLLED_BACK);

            then(thumbnailStorage).should(never()).delete(any());
        }

        @Test
        @DisplayName("커밋에 성공하면 올린 썸네일을 지우지 않는다")
        void keepsThumbnailWhenCommitted() {
            givenSaveReturnsSameContent();
            MultipartFile thumbnail = pngFile();
            given(thumbnailStorage.upload(thumbnail)).willReturn(UPLOADED_URL);

            contentService.create(request(List.of("SF")), thumbnail);
            completeTransaction(STATUS_COMMITTED);

            then(thumbnailStorage).should(never()).delete(any());
        }

        @Test
        @DisplayName("save()는 성공했지만 커밋 단계에서 롤백되면, 올린 썸네일을 한 번 지운다")
        void deletesThumbnailWhenRolledBackAtCommit() {
            givenSaveReturnsSameContent();
            MultipartFile thumbnail = pngFile();
            given(thumbnailStorage.upload(thumbnail)).willReturn(UPLOADED_URL);

            contentService.create(request(List.of("SF")), thumbnail);
            completeTransaction(STATUS_ROLLED_BACK);

            then(thumbnailStorage).should().delete(UPLOADED_URL);
        }

        @Test
        @DisplayName("save()에서 바로 실패해도 원래 예외를 그대로 던지고, 롤백되면 올린 썸네일을 한 번 지운다")
        void deletesThumbnailWhenSaveFails() {
            MultipartFile thumbnail = pngFile();
            given(thumbnailStorage.upload(thumbnail)).willReturn(UPLOADED_URL);
            given(contentRepository.save(any(Content.class)))
                    .willThrow(new DataIntegrityViolationException("저장 실패"));

            assertThatThrownBy(() -> contentService.create(request(List.of("SF")), thumbnail))
                    .isInstanceOf(DataIntegrityViolationException.class);
            completeTransaction(STATUS_ROLLED_BACK);

            then(thumbnailStorage).should().delete(UPLOADED_URL);
        }
    }

    @Nested
    @DisplayName("콘텐츠 단건 조회")
    class Find {

        @Test
        @DisplayName("삭제되지 않은 콘텐츠를 찾아 응답으로 바꿔 돌려준다")
        void returnsFoundContent() {
            UUID id = UUID.randomUUID();
            Content content =
                    Content.createManual(
                            ContentType.movie, "인셉션", "꿈속의 꿈", UPLOADED_URL, Set.of("SF", "스릴러"));
            given(contentRepository.findByIdAndDeletedAtIsNull(id))
                    .willReturn(Optional.of(content));

            ContentDto result = contentService.find(id);

            assertThat(result.type()).isEqualTo(ContentType.movie);
            assertThat(result.title()).isEqualTo("인셉션");
            assertThat(result.description()).isEqualTo("꿈속의 꿈");
            assertThat(result.thumbnailUrl()).isEqualTo(UPLOADED_URL);
            assertThat(result.tags()).containsExactlyInAnyOrder("SF", "스릴러");
        }

        @Test
        @DisplayName("없거나 삭제된 콘텐츠면 CONTENT_NOT_FOUND를 던진다")
        void throwsWhenNotFound() {
            UUID id = UUID.randomUUID();
            given(contentRepository.findByIdAndDeletedAtIsNull(id)).willReturn(Optional.empty());

            assertThatThrownBy(() -> contentService.find(id))
                    .isInstanceOfSatisfying(
                            MoplException.class,
                            e ->
                                    assertThat(e.getErrorType().name())
                                            .isEqualTo("CONTENT_NOT_FOUND"));
        }

        // Content에는 @SQLRestriction이 없어 findById는 논리 삭제된 행까지 찾는다
        @Test
        @DisplayName("삭제된 콘텐츠까지 찾는 findById는 쓰지 않는다")
        void doesNotUseFindById() {
            UUID id = UUID.randomUUID();
            given(contentRepository.findByIdAndDeletedAtIsNull(id)).willReturn(Optional.empty());

            assertThatThrownBy(() -> contentService.find(id)).isInstanceOf(MoplException.class);

            then(contentRepository).should(never()).findById(any());
        }
    }

    @Nested
    @DisplayName("콘텐츠 목록 조회")
    class FindAll {

        // 저장소는 다음 페이지가 있는지 알 수 있도록 limit보다 1개 더 가져온다
        @Test
        @DisplayName("저장소가 limit보다 1개 더 주면 limit개만 돌려주고 hasNext는 true다")
        void trimsExtraItemAndReportsNext() {
            ContentSearchRequest request = requestWithLimit(2);
            given(contentRepository.search(request))
                    .willReturn(List.of(contentOf("셋째"), contentOf("둘째"), contentOf("첫째")));

            CursorResponse<ContentDto> result = contentService.findAll(request);

            assertThat(result.data()).extracting(ContentDto::title).containsExactly("셋째", "둘째");
            assertThat(result.hasNext()).isTrue();
        }

        @Test
        @DisplayName("저장소가 limit개 이하를 주면 전부 돌려주고 hasNext는 false다")
        void returnsAllWhenNoMore() {
            ContentSearchRequest request = requestWithLimit(2);
            given(contentRepository.search(request))
                    .willReturn(List.of(contentOf("둘째"), contentOf("첫째")));

            CursorResponse<ContentDto> result = contentService.findAll(request);

            assertThat(result.data()).extracting(ContentDto::title).containsExactly("둘째", "첫째");
            assertThat(result.hasNext()).isFalse();
        }

        @Test
        @DisplayName("결과가 없으면 빈 목록과 hasNext false를 돌려준다")
        void returnsEmpty() {
            ContentSearchRequest request = requestWithLimit(2);
            given(contentRepository.search(request)).willReturn(List.of());

            CursorResponse<ContentDto> result = contentService.findAll(request);

            assertThat(result.data()).isEmpty();
            assertThat(result.hasNext()).isFalse();
        }

        @Test
        @DisplayName("totalCount는 저장소가 센 전체 개수이고, 요청한 정렬 정보를 그대로 돌려준다")
        void returnsTotalCountAndSortInfo() {
            ContentSearchRequest request = requestWithLimit(2);
            given(contentRepository.search(request)).willReturn(List.of(contentOf("첫째")));
            given(contentRepository.searchContent(request)).willReturn(42L);

            CursorResponse<ContentDto> result = contentService.findAll(request);

            assertThat(result.totalCount()).isEqualTo(42L);
            assertThat(result.sortBy()).isEqualTo("createdAt");
            assertThat(result.sortDirection()).isEqualTo(SortDirection.DESCENDING);
        }

        // 확인용으로 1개 더 가져온 항목을 책갈피로 쓰면 그 항목이 다음 페이지에서 빠진다
        @Test
        @DisplayName("다음 페이지가 있으면 nextIdAfter는 돌려준 목록의 마지막 항목 id다 (잘라낸 항목이 아님)")
        void usesLastReturnedItemAsNextIdAfter() {
            ContentSearchRequest request = request(2, "createdAt");
            UUID lastReturned = UUID.randomUUID();
            given(contentRepository.search(request))
                    .willReturn(
                            List.of(
                                    contentWith(UUID.randomUUID(), 0, 0.0),
                                    contentWith(lastReturned, 0, 0.0),
                                    contentWith(UUID.randomUUID(), 0, 0.0)));

            CursorResponse<ContentDto> result = contentService.findAll(request);

            assertThat(result.nextIdAfter()).isEqualTo(lastReturned);
        }

        @Test
        @DisplayName("createdAt 정렬이면 nextCursor는 마지막 항목의 만든 시각이다")
        void usesCreatedAtAsNextCursor() {
            ContentSearchRequest request = request(1, "createdAt");
            Content last = contentWith(UUID.randomUUID(), 0, 0.0);
            ReflectionTestUtils.setField(last, "createdAt", Instant.parse("2026-12-01T00:00:03Z"));
            given(contentRepository.search(request))
                    .willReturn(List.of(last, contentWith(UUID.randomUUID(), 0, 0.0)));

            CursorResponse<ContentDto> result = contentService.findAll(request);

            assertThat(result.nextCursor()).isEqualTo("2026-12-01T00:00:03Z");
        }

        @Test
        @DisplayName("watcherCount 정렬이면 nextCursor는 마지막 항목의 시청자 수다")
        void usesWatcherCountAsNextCursor() {
            ContentSearchRequest request = request(1, "watcherCount");
            given(contentRepository.search(request))
                    .willReturn(
                            List.of(
                                    contentWith(UUID.randomUUID(), 120, 0.0),
                                    contentWith(UUID.randomUUID(), 7, 0.0)));

            CursorResponse<ContentDto> result = contentService.findAll(request);

            assertThat(result.nextCursor()).isEqualTo("120");
        }

        @Test
        @DisplayName("rate 정렬이면 nextCursor는 마지막 항목의 평점이다")
        void usesAverageRatingAsNextCursor() {
            ContentSearchRequest request = request(1, "rate");
            given(contentRepository.search(request))
                    .willReturn(
                            List.of(
                                    contentWith(UUID.randomUUID(), 0, 4.5),
                                    contentWith(UUID.randomUUID(), 0, 1.0)));

            CursorResponse<ContentDto> result = contentService.findAll(request);

            assertThat(result.nextCursor()).isEqualTo("4.5");
        }

        @Test
        @DisplayName("다음 페이지가 없으면 nextCursor와 nextIdAfter는 null이다")
        void returnsNoCursorOnLastPage() {
            ContentSearchRequest request = request(2, "rate");
            given(contentRepository.search(request))
                    .willReturn(List.of(contentWith(UUID.randomUUID(), 0, 4.5)));

            CursorResponse<ContentDto> result = contentService.findAll(request);

            assertThat(result.nextCursor()).isNull();
            assertThat(result.nextIdAfter()).isNull();
        }

        private ContentSearchRequest request(int limit, String sortBy) {
            return new ContentSearchRequest(
                    null, null, null, null, null, limit, sortBy, SortDirection.DESCENDING);
        }

        // id·통계는 DB나 다른 도메인이 채우는 값이라 테스트에서는 직접 넣어 준다
        private Content contentWith(UUID id, long watcherCount, double averageRating) {
            Content content = contentOf("제목");
            ReflectionTestUtils.setField(content, "id", id);
            ReflectionTestUtils.setField(
                    content, "createdAt", Instant.parse("2026-12-01T00:00:00Z"));
            ReflectionTestUtils.setField(content, "watcherCount", watcherCount);
            ReflectionTestUtils.setField(content, "averageRating", averageRating);
            return content;
        }

        private ContentSearchRequest requestWithLimit(int limit) {
            return new ContentSearchRequest(
                    null, null, null, null, null, limit, "createdAt", SortDirection.DESCENDING);
        }

        private Content contentOf(String title) {
            Content content =
                    Content.createManual(
                            ContentType.movie, title, "설명", UPLOADED_URL, Set.of("SF"));
            // 만든 시각은 저장할 때 채워지는 값이라, 저장하지 않은 객체에는 직접 넣어 준다
            ReflectionTestUtils.setField(
                    content, "createdAt", Instant.parse("2026-12-01T00:00:00Z"));
            return content;
        }
    }

    @Nested
    @DisplayName("다른 도메인용 조회 — 존재 확인, ID별 요약 일괄 조회")
    class PublicPort {

        // Content에는 @SQLRestriction이 없어 기본 existsById는 논리 삭제된 행도 있다고 답한다
        @Test
        @DisplayName("존재 확인은 삭제되지 않은 콘텐츠만 세는 조회를 쓴다")
        void existsByIdExcludesSoftDeleted() {
            UUID id = UUID.randomUUID();
            given(contentRepository.existsByIdAndDeletedAtIsNull(id)).willReturn(true);

            assertThat(contentService.existsById(id)).isTrue();

            then(contentRepository).should(never()).existsById(any());
        }

        @Test
        @DisplayName("ID가 없으면(null·빈 목록) 저장소를 부르지 않고 빈 결과를 준다")
        void returnsEmptyWithoutQueryWhenNoIds() {
            assertThat(contentService.getSummariesByIds(null)).isEmpty();
            assertThat(contentService.getSummariesByIds(List.of())).isEmpty();

            then(contentRepository).shouldHaveNoInteractions();
        }

        @Test
        @DisplayName("같은 ID가 여러 번 와도 저장소에는 한 번씩만 넘긴다")
        void removesDuplicateIdsBeforeQuery() {
            UUID id = UUID.randomUUID();
            given(contentRepository.findAllByIdInAndDeletedAtIsNull(any())).willReturn(List.of());

            contentService.getSummariesByIds(List.of(id, id, id));

            ArgumentCaptor<Collection<UUID>> captor = ArgumentCaptor.captor();
            then(contentRepository).should().findAllByIdInAndDeletedAtIsNull(captor.capture());
            assertThat(captor.getValue()).containsExactly(id);
        }

        @Test
        @DisplayName("찾은 콘텐츠를 요약으로 바꿔 ID로 찾을 수 있게 돌려준다")
        void mapsFoundContentsById() {
            UUID id = UUID.randomUUID();
            Content content =
                    Content.createManual(
                            ContentType.movie, "인셉션", "꿈속의 꿈", UPLOADED_URL, Set.of("SF", "스릴러"));
            ReflectionTestUtils.setField(content, "id", id);
            ReflectionTestUtils.setField(content, "averageRating", 4.5);
            ReflectionTestUtils.setField(content, "reviewCount", 10);
            given(contentRepository.findAllByIdInAndDeletedAtIsNull(any()))
                    .willReturn(List.of(content));

            Map<UUID, ContentSummary> result = contentService.getSummariesByIds(List.of(id));

            assertThat(result).containsOnlyKeys(id);
            ContentSummary summary = result.get(id);
            assertThat(summary.id()).isEqualTo(id);
            assertThat(summary.type()).isEqualTo(ContentType.movie);
            assertThat(summary.title()).isEqualTo("인셉션");
            assertThat(summary.description()).isEqualTo("꿈속의 꿈");
            assertThat(summary.thumbnailUrl()).isEqualTo(UPLOADED_URL);
            assertThat(summary.tags()).containsExactlyInAnyOrder("SF", "스릴러");
            assertThat(summary.averageRating()).isEqualTo(4.5);
            assertThat(summary.reviewCount()).isEqualTo(10);
        }

        // 저장소가 논리 삭제된 것과 없는 ID를 빼고 주므로, 결과에도 그 ID는 없어야 한다
        @Test
        @DisplayName("저장소가 찾지 못한 ID는 결과에 넣지 않는다")
        void omitsIdsNotFound() {
            UUID missing = UUID.randomUUID();
            given(contentRepository.findAllByIdInAndDeletedAtIsNull(any())).willReturn(List.of());

            assertThat(contentService.getSummariesByIds(List.of(missing))).isEmpty();
        }
    }

    // 트랜잭션이 끝났을 때 Spring이 하는 일을 흉내 — 등록된 콜백에 결과를 알려 줌
    private static void completeTransaction(int status) {
        for (TransactionSynchronization synchronization :
                TransactionSynchronizationManager.getSynchronizations()) {
            synchronization.afterCompletion(status);
        }
    }

    private void givenSaveReturnsSameContent() {
        given(contentRepository.save(any(Content.class)))
                .willAnswer(invocation -> invocation.getArgument(0));
    }

    private Content savedContent() {
        ArgumentCaptor<Content> captor = ArgumentCaptor.forClass(Content.class);
        then(contentRepository).should().save(captor.capture());
        return captor.getValue();
    }

    private static ContentCreateRequest request(List<String> tags) {
        return new ContentCreateRequest(ContentType.movie, "인셉션", "꿈속의 꿈", tags);
    }

    private static MultipartFile pngFile() {
        return new MockMultipartFile("thumbnail", "poster.png", "image/png", new byte[] {1, 2, 3});
    }
}
