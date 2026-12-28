package com.sprint.mopl.content.adapter.persistence;

import static com.sprint.mopl.content.domain.QContent.content;

import com.querydsl.jpa.impl.JPAQueryFactory;
import com.sprint.mopl.content.adapter.web.dto.request.ContentSearchRequest;
import com.sprint.mopl.content.domain.Content;
import java.util.List;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class ContentQuerydslRepositoryImpl implements ContentQuerydslRepository {

    private final JPAQueryFactory jpaQueryFactory;

    @Override
    public List<Content> search(ContentSearchRequest request) {
        return jpaQueryFactory
                .selectFrom(content)
                .where(content.deletedAt.isNull())
                .orderBy(content.createdAt.desc(), content.id.desc())
                .limit(request.limit() + 1)
                .fetch();
    }

    @Override
    public long searchContent(ContentSearchRequest request) {
        Long count =
                jpaQueryFactory
                        .select(content.count())
                        .from(content)
                        .where(content.deletedAt.isNull())
                        .fetchOne();
        return count == null ? 0 : count;
    }
}
