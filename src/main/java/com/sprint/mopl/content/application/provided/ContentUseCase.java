package com.sprint.mopl.content.application.provided;

import com.sprint.mopl.content.adapter.web.dto.request.ContentCreateRequest;
import com.sprint.mopl.content.adapter.web.dto.request.ContentSearchRequest;
import com.sprint.mopl.content.adapter.web.dto.response.ContentDto;
import com.sprint.mopl.content.adapter.web.dto.response.ContentSummary;
import com.sprint.mopl.global.dto.CursorResponse;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import org.springframework.web.multipart.MultipartFile;

public interface ContentUseCase {

    ContentDto create(ContentCreateRequest request, MultipartFile thumbnail);

    ContentDto find(UUID contentId);

    CursorResponse<ContentDto> findAll(ContentSearchRequest request);

    boolean existsById(UUID contentId);

    Map<UUID, ContentSummary> getSummariesByIds(Collection<UUID> contentIds);
}
