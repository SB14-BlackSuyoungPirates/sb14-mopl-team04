package com.sprint.mopl.content.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

import com.sprint.mopl.content.adapter.persistence.ContentRepository;
import com.sprint.mopl.content.adapter.web.dto.request.ContentCreateRequest;
import com.sprint.mopl.content.adapter.web.dto.response.ContentDto;
import com.sprint.mopl.content.application.required.ThumbnailStorage;
import com.sprint.mopl.content.domain.Content;
import com.sprint.mopl.content.domain.ContentSource;
import com.sprint.mopl.global.type.ContentType;
import java.util.List;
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
import org.springframework.web.multipart.MultipartFile;

@ExtendWith(MockitoExtension.class)
class ContentServiceTest {

    private static final String UPLOADED_URL =
            "https://test-bucket.s3.ap-northeast-2.amazonaws.com/contents/uploaded";

    @Mock private ContentRepository contentRepository;
    @Mock private ThumbnailStorage thumbnailStorage;

    @InjectMocks private ContentService contentService;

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

    @Nested
    @DisplayName("콘텐츠 생성 — DB 저장 실패")
    class SaveFailure {

        @Test
        @DisplayName("썸네일 없이 저장에 실패하면 지울 파일이 없으므로 저장소 삭제를 호출하지 않는다")
        void doesNotDeleteWhenNothingWasUploaded() {
            given(contentRepository.save(any(Content.class)))
                    .willThrow(new DataIntegrityViolationException("저장 실패"));

            assertThatThrownBy(() -> contentService.create(request(List.of("SF")), null))
                    .isInstanceOf(DataIntegrityViolationException.class);

            then(thumbnailStorage).should(never()).delete(any());
        }

        // [red] 아직 구현 전 — ContentService가 저장 실패 시 thumbnailStorage.delete(url)을 호출하면 통과한다
        @Test
        @DisplayName("썸네일을 올린 뒤 저장에 실패하면, 올린 파일을 지우고 원래 예외를 다시 던진다")
        void deletesUploadedThumbnailWhenSaveFails() {
            MultipartFile thumbnail = pngFile();
            given(thumbnailStorage.upload(thumbnail)).willReturn(UPLOADED_URL);
            given(contentRepository.save(any(Content.class)))
                    .willThrow(new DataIntegrityViolationException("저장 실패"));

            assertThatThrownBy(() -> contentService.create(request(List.of("SF")), thumbnail))
                    .isInstanceOf(DataIntegrityViolationException.class);

            then(thumbnailStorage).should().delete(UPLOADED_URL);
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
