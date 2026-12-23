package com.sprint.mopl.content.application;

import com.sprint.mopl.content.adapter.persistence.ContentRepository;
import com.sprint.mopl.content.adapter.web.dto.request.ContentCreateRequest;
import com.sprint.mopl.content.adapter.web.dto.response.ContentDto;
import com.sprint.mopl.content.application.provided.ContentUseCase;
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

    @Override
    @Transactional
    public ContentDto create(ContentCreateRequest request, MultipartFile thumbnail) {
        String thumbnailUrl = "";

        Content content =
                Content.createManual(
                        request.type(),
                        request.title(),
                        request.description(),
                        thumbnailUrl,
                        new HashSet<>(request.tags()));

        Content save = contentRepository.save(content);

        return ContentDto.from(save);
    }
}
