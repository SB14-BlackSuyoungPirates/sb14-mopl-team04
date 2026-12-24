package com.sprint.mopl.content.application.provided;

import com.sprint.mopl.content.adapter.web.dto.request.ContentCreateRequest;
import com.sprint.mopl.content.adapter.web.dto.response.ContentDto;
import java.util.UUID;
import org.springframework.web.multipart.MultipartFile;

public interface ContentUseCase {

    ContentDto create(ContentCreateRequest request, MultipartFile thumbnail);

    ContentDto find(UUID contentId);
}
