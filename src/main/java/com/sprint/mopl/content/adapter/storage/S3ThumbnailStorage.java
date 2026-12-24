package com.sprint.mopl.content.adapter.storage;

import com.sprint.mopl.content.application.required.ThumbnailStorage;
import com.sprint.mopl.content.domain.exception.ContentErrorType;
import com.sprint.mopl.global.config.S3Properties;
import com.sprint.mopl.global.exception.MoplException;
import io.awspring.cloud.s3.ObjectMetadata;
import io.awspring.cloud.s3.S3Exception;
import io.awspring.cloud.s3.S3Resource;
import io.awspring.cloud.s3.S3Template;
import java.io.IOException;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Component
@RequiredArgsConstructor
public class S3ThumbnailStorage implements ThumbnailStorage {

    private final S3Template s3Template;
    private final S3Properties s3Properties;

    @Override
    public String upload(MultipartFile file) {

        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new MoplException(ContentErrorType.INVALID_THUMBNAIL_TYPE);
        }

        String key = "contents/" + UUID.randomUUID();

        try {
            S3Resource resource =
                    s3Template.upload(
                            s3Properties.bucket(),
                            key,
                            file.getInputStream(),
                            ObjectMetadata.builder().contentType(file.getContentType()).build());

            return resource.getURL().toString();
        } catch (IOException | S3Exception e) {
            throw new MoplException(ContentErrorType.THUMBNAIL_UPLOAD_FAILED, e);
        }
    }

    @Override
    public void delete(String url) {
        // TODO: 생성 실패 시 정리와 썸네일 교체에 필요 — 아직 구현 전이라 호출해도 파일이 지워지지 않음
    }
}
