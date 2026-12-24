package com.sprint.mopl.content.application;

import com.sprint.mopl.content.adapter.persistence.ContentRepository;
import com.sprint.mopl.content.adapter.web.dto.request.ContentCreateRequest;
import com.sprint.mopl.content.adapter.web.dto.response.ContentDto;
import com.sprint.mopl.content.application.provided.ContentUseCase;
import com.sprint.mopl.content.application.required.ThumbnailStorage;
import com.sprint.mopl.content.domain.Content;
import java.util.HashSet;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class ContentService implements ContentUseCase {

    private final ContentRepository contentRepository;
    private final ThumbnailStorage thumbnailStorage;

    @Override
    @Transactional
    public ContentDto create(ContentCreateRequest request, MultipartFile thumbnail) {
        String thumbnailUrl = "";
        if (thumbnail != null && !thumbnail.isEmpty()) {
            thumbnailUrl = thumbnailStorage.upload(thumbnail);
        }

        Content content =
                Content.createManual(
                        request.type(),
                        request.title(),
                        request.description(),
                        thumbnailUrl,
                        new HashSet<>(request.tags()));

        Content saved;

        try {
            saved = contentRepository.save(content);
        } catch (RuntimeException e) {
            if (!thumbnailUrl.isEmpty()) {
                thumbnailStorage.delete(thumbnailUrl);
            }
            throw e;
        }

        return ContentDto.from(saved);
    }
}
