package com.sprint.mopl.content.application;

import com.sprint.mopl.content.adapter.persistence.ContentRepository;
import com.sprint.mopl.content.adapter.web.dto.request.ContentCreateRequest;
import com.sprint.mopl.content.adapter.web.dto.response.ContentDto;
import com.sprint.mopl.content.application.provided.ContentUseCase;
import com.sprint.mopl.content.application.required.ThumbnailStorage;
import com.sprint.mopl.content.domain.Content;
import com.sprint.mopl.content.domain.exception.ContentErrorType;
import com.sprint.mopl.global.exception.MoplException;
import java.util.HashSet;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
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
            deleteThumbnailOnRollback(thumbnailUrl);
        }

        Content content =
                Content.createManual(
                        request.type(),
                        request.title(),
                        request.description(),
                        thumbnailUrl,
                        new HashSet<>(request.tags()));

        Content saved = contentRepository.save(content);

        return ContentDto.from(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ContentDto find(UUID contentId) {

        Content content =
                contentRepository
                        .findByIdAndDeletedAtIsNull(contentId)
                        .orElseThrow(() -> new MoplException(ContentErrorType.CONTENT_NOT_FOUND));

        return ContentDto.from(content);
    }

    private void deleteThumbnailOnRollback(String thumbnail) {
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCompletion(int status) {

                        if (status == STATUS_ROLLED_BACK) {

                            thumbnailStorage.delete(thumbnail);
                        }
                    }
                });
    }
}
