package com.sprint.mopl.content.adapter.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;

import com.sprint.mopl.global.config.S3Properties;
import com.sprint.mopl.global.exception.MoplException;
import io.awspring.cloud.s3.ObjectMetadata;
import io.awspring.cloud.s3.S3Exception;
import io.awspring.cloud.s3.S3Resource;
import io.awspring.cloud.s3.S3Template;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.exception.SdkClientException;

@ExtendWith(MockitoExtension.class)
class S3ThumbnailStorageTest {

    private static final String BUCKET = "test-bucket";
    private static final String OBJECT_URL =
            "https://test-bucket.s3.ap-northeast-2.amazonaws.com/contents/uploaded";

    @Mock private S3Template s3Template;
    @Mock private S3Resource s3Resource;

    private S3ThumbnailStorage storage;

    @BeforeEach
    void setUp() {
        storage = new S3ThumbnailStorage(s3Template, new S3Properties(BUCKET));
    }

    @Nested
    @DisplayName("업로드 성공")
    class UploadSuccess {

        @Test
        @DisplayName("설정된 버킷에 올리고, 올라간 객체의 URL을 돌려준다")
        void uploadsToConfiguredBucketAndReturnsUrl() throws Exception {
            givenUploadSucceeds();

            String url = storage.upload(pngFile());

            assertThat(url).isEqualTo(OBJECT_URL);
            then(s3Template)
                    .should()
                    .upload(
                            eq(BUCKET),
                            anyString(),
                            any(InputStream.class),
                            any(ObjectMetadata.class));
        }

        @Test
        @DisplayName("키는 contents/ 아래에 만들고, 원본 파일명은 쓰지 않는다 — 덮어쓰기·경로 조작 방지")
        void createsKeyUnderContentsPrefixWithoutOriginalFilename() throws Exception {
            givenUploadSucceeds();

            storage.upload(pngFile());

            String key = capturedKeys(1).getValue();
            assertThat(key).startsWith("contents/");
            assertThat(key).doesNotContain("poster");
        }

        @Test
        @DisplayName("같은 파일을 두 번 올려도 키가 서로 다르다")
        void createsDifferentKeyForEachUpload() throws Exception {
            givenUploadSucceeds();

            storage.upload(pngFile());
            storage.upload(pngFile());

            assertThat(capturedKeys(2).getAllValues()).doesNotHaveDuplicates().hasSize(2);
        }

        @Test
        @DisplayName("파일의 Content-Type을 S3 메타데이터로 넘긴다 — 없으면 브라우저가 이미지를 내려받기로 처리함")
        void passesContentTypeAsMetadata() throws Exception {
            givenUploadSucceeds();

            storage.upload(pngFile());

            ArgumentCaptor<ObjectMetadata> metadata = ArgumentCaptor.forClass(ObjectMetadata.class);
            then(s3Template)
                    .should()
                    .upload(anyString(), anyString(), any(InputStream.class), metadata.capture());
            assertThat(metadata.getValue().getContentType()).isEqualTo("image/png");
        }

        @Test
        @DisplayName("파일 내용을 그대로 올린다")
        void uploadsFileBytes() throws Exception {
            givenUploadSucceeds();

            storage.upload(pngFile());

            ArgumentCaptor<InputStream> body = ArgumentCaptor.forClass(InputStream.class);
            then(s3Template)
                    .should()
                    .upload(anyString(), anyString(), body.capture(), any(ObjectMetadata.class));
            assertThat(body.getValue().readAllBytes()).containsExactly(1, 2, 3);
        }
    }

    // [red] 아직 구현 전 — 아래 세 테스트는 S3ThumbnailStorage에 검증·예외 변환을 넣으면 통과한다
    // 필요한 것: ContentErrorType에 INVALID_THUMBNAIL_TYPE(400), THUMBNAIL_UPLOAD_FAILED(500) 추가
    @Nested
    @DisplayName("업로드 거부·실패")
    class UploadFailure {

        @Test
        @DisplayName("이미지가 아닌 파일은 INVALID_THUMBNAIL_TYPE으로 거부하고 S3에 올리지 않는다")
        void rejectsNonImageFile() {
            MultipartFile pdf =
                    new MockMultipartFile(
                            "thumbnail", "doc.pdf", "application/pdf", new byte[] {1, 2, 3});

            assertThatThrownBy(() -> storage.upload(pdf))
                    .isInstanceOfSatisfying(
                            MoplException.class,
                            e ->
                                    assertThat(e.getErrorType().name())
                                            .isEqualTo("INVALID_THUMBNAIL_TYPE"));

            then(s3Template).should(never()).upload(any(), any(), any(), any());
        }

        @Test
        @DisplayName("S3 통신이 실패하면 THUMBNAIL_UPLOAD_FAILED로 바꿔 던지고 원인을 보존한다")
        void wrapsS3Failure() {
            // S3Template은 AWS SDK 예외를 그대로 던지지 않고 자체 S3Exception으로 감싸서 던진다
            S3Exception s3Failure =
                    new S3Exception(
                            "Failed to upload object", new RuntimeException("Access Denied"));
            given(s3Template.upload(any(), any(), any(), any())).willThrow(s3Failure);

            assertThatThrownBy(() -> storage.upload(pngFile()))
                    .isInstanceOfSatisfying(
                            MoplException.class,
                            e ->
                                    assertThat(e.getErrorType().name())
                                            .isEqualTo("THUMBNAIL_UPLOAD_FAILED"))
                    .hasCause(s3Failure);
        }

        @Test
        @DisplayName("파일을 읽지 못하면 THUMBNAIL_UPLOAD_FAILED로 바꿔 던지고 원인을 보존한다")
        void wrapsFileReadFailure() throws Exception {
            IOException readFailure = new IOException("읽기 실패");
            MultipartFile broken = mock(MultipartFile.class);
            lenient().when(broken.getContentType()).thenReturn("image/png");
            given(broken.getInputStream()).willThrow(readFailure);

            assertThatThrownBy(() -> storage.upload(broken))
                    .isInstanceOfSatisfying(
                            MoplException.class,
                            e ->
                                    assertThat(e.getErrorType().name())
                                            .isEqualTo("THUMBNAIL_UPLOAD_FAILED"))
                    .hasCause(readFailure);
        }
    }

    // S3Template은 넘겨받은 입력 스트림을 닫지 않으므로 여는 쪽(어댑터)이 닫아야 한다
    @Nested
    @DisplayName("입력 스트림 정리")
    class StreamCleanup {

        @Test
        @DisplayName("업로드에 성공하면 파일 입력 스트림을 닫는다")
        void closesStreamAfterSuccess() throws Exception {
            givenUploadSucceeds();
            TrackingInputStream stream = new TrackingInputStream();

            storage.upload(fileBackedBy(stream));

            assertThat(stream.closed).isTrue();
        }

        @Test
        @DisplayName("업로드가 실패해도 파일 입력 스트림을 닫는다")
        void closesStreamWhenUploadFails() throws Exception {
            given(s3Template.upload(any(), any(), any(), any()))
                    .willThrow(new S3Exception("Failed to upload object", new RuntimeException()));
            TrackingInputStream stream = new TrackingInputStream();
            MultipartFile file = fileBackedBy(stream);

            assertThatThrownBy(() -> storage.upload(file)).isInstanceOf(MoplException.class);

            assertThat(stream.closed).isTrue();
        }

        private MultipartFile fileBackedBy(InputStream stream) throws IOException {
            MultipartFile file = mock(MultipartFile.class);
            given(file.getContentType()).willReturn("image/png");
            given(file.getInputStream()).willReturn(stream);
            return file;
        }
    }

    @Nested
    @DisplayName("삭제")
    class Delete {

        @Test
        @DisplayName("URL 마지막 조각으로 contents/ 키를 만들어 설정된 버킷에서 지운다")
        void deletesObjectByKeyFromUrl() {
            storage.delete(OBJECT_URL);

            then(s3Template).should().deleteObject(BUCKET, "contents/uploaded");
        }

        // S3Template.deleteObject는 upload와 달리 예외를 감싸지 않고 AWS SDK 예외를 그대로 던진다
        @Test
        @DisplayName("S3 삭제가 실패해도 예외를 밖으로 던지지 않는다 — 정리 실패가 원래 오류를 가리면 안 됨")
        void swallowsDeleteFailure() {
            willThrow(SdkClientException.create("Unable to execute HTTP request"))
                    .given(s3Template)
                    .deleteObject(BUCKET, "contents/uploaded");

            assertThatCode(() -> storage.delete(OBJECT_URL)).doesNotThrowAnyException();
        }
    }

    private void givenUploadSucceeds() throws IOException {
        given(s3Template.upload(any(), any(), any(), any())).willReturn(s3Resource);
        given(s3Resource.getURL()).willReturn(URI.create(OBJECT_URL).toURL());
    }

    private ArgumentCaptor<String> capturedKeys(int uploadCount) {
        ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
        then(s3Template)
                .should(times(uploadCount))
                .upload(
                        anyString(),
                        key.capture(),
                        any(InputStream.class),
                        any(ObjectMetadata.class));
        return key;
    }

    private static MultipartFile pngFile() {
        return new MockMultipartFile("thumbnail", "poster.png", "image/png", new byte[] {1, 2, 3});
    }

    // close()가 불렸는지 기억하는 스트림
    private static class TrackingInputStream extends ByteArrayInputStream {

        private boolean closed;

        TrackingInputStream() {
            super(new byte[] {1, 2, 3});
        }

        @Override
        public void close() throws IOException {
            closed = true;
            super.close();
        }
    }
}
