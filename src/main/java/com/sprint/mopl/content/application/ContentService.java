package com.sprint.mopl.content.application;

import com.sprint.mopl.content.adapter.persistence.ContentRepository;
import com.sprint.mopl.content.adapter.web.dto.request.ContentCreateRequest;
import com.sprint.mopl.content.adapter.web.dto.request.ContentSearchRequest;
import com.sprint.mopl.content.adapter.web.dto.response.ContentDto;
import com.sprint.mopl.content.adapter.web.dto.response.ContentSummary;
import com.sprint.mopl.content.application.provided.ContentUseCase;
import com.sprint.mopl.content.application.required.ThumbnailStorage;
import com.sprint.mopl.content.domain.Content;
import com.sprint.mopl.content.domain.exception.ContentErrorType;
import com.sprint.mopl.global.dto.CursorResponse;
import com.sprint.mopl.global.exception.MoplException;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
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

    @Override
    @Transactional(readOnly = true)
    public CursorResponse<ContentDto> findAll(ContentSearchRequest request) {
        List<Content> contents = contentRepository.search(request);

        boolean hasNext = contents.size() > request.limit();
        if (hasNext) {
            contents = contents.subList(0, request.limit());
        }

        String nextCursor = null;
        UUID nextIdAfter = null;
        if (hasNext) {
            Content last = contents.get(contents.size() - 1);
            nextCursor = cursorValue(last, request.sortBy());
            nextIdAfter = last.getId();
        }

        List<ContentDto> data = contents.stream().map(ContentDto::from).toList();
        long totalCount = contentRepository.searchContent(request);

        return new CursorResponse<>(
                data,
                nextCursor,
                nextIdAfter,
                hasNext,
                totalCount,
                request.sortBy(),
                request.sortDirection());
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsById(UUID contentId) {
        return contentRepository.existsByIdAndDeletedAtIsNull(contentId);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, ContentSummary> getSummariesByIds(Collection<UUID> contentIds) {
        if (contentIds == null || contentIds.isEmpty()) {
            return Map.of();
        }

        List<Content> contents =
                contentRepository.findAllByIdInAndDeletedAtIsNull(new HashSet<>(contentIds));

        Map<UUID, ContentSummary> result = new HashMap<>();
        for (Content content : contents) {
            result.put(content.getId(), ContentSummary.from(content));
        }
        return result;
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

    private String cursorValue(Content content, String sortBy) {
        return switch (sortBy) {
            case "createdAt" -> content.getCreatedAt().toString();
            case "watcherCount" -> String.valueOf(content.getWatcherCount());
            case "rate" -> String.valueOf(content.getAverageRating());
            default -> throw new IllegalArgumentException("지원하지 않는 정렬: " + sortBy);
        };
    }
}
