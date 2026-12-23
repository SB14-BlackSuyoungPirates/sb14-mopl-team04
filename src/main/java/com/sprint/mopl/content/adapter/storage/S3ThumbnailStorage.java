package com.sprint.mopl.content.adapter.storage;

import com.sprint.mopl.content.application.required.ThumbnailStorage;
import com.sprint.mopl.global.config.S3Properties;
import io.awspring.cloud.s3.ObjectMetadata;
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
        String key = "contents/" + UUID.randomUUID();

        try {
            S3Resource resource =
                    s3Template.upload(
                            s3Properties.bucket(),
                            key,
                            file.getInputStream(),
                            ObjectMetadata.builder().contentType(file.getContentType()).build());

            return resource.getURL().toString();
        } catch (IOException e) {
            throw new IllegalStateException("썸네일 업로드 실패", e);
        }
    }

    @Override
    public void delete(String url) {}
}
