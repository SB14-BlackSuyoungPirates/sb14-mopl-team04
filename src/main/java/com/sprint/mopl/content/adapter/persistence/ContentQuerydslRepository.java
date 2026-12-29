package com.sprint.mopl.content.adapter.persistence;

import com.sprint.mopl.content.adapter.web.dto.request.ContentSearchRequest;
import com.sprint.mopl.content.domain.Content;
import java.util.List;

public interface ContentQuerydslRepository {

    List<Content> search(ContentSearchRequest request);

    long searchContent(ContentSearchRequest request);
}
