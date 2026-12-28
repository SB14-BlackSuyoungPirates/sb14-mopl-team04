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
import java.io.InputStream;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Slf4j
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

        try (InputStream input = file.getInputStream()) {
            S3Resource resource =
                    s3Template.upload(
                            s3Properties.bucket(),
                            key,
                            input,
                            ObjectMetadata.builder().contentType(file.getContentType()).build());

            return resource.getURL().toString();
        } catch (IOException | S3Exception e) {
            throw new MoplException(ContentErrorType.THUMBNAIL_UPLOAD_FAILED, e);
        }
    }

    @Override
    public void delete(String url) {
        String key = "contents/" + url.substring(url.lastIndexOf('/') + 1);
        try {
            s3Template.deleteObject(s3Properties.bucket(), key);
        } catch (RuntimeException e) {
            log.warn("썸네일 삭제 실패: key = {}", key, e);
        }
    }
}
