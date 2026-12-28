package com.sprint.mopl.content.adapter.persistence;

import static com.sprint.mopl.content.domain.QContent.content;

import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.ComparableExpressionBase;
import com.querydsl.jpa.impl.JPAQueryFactory;
import com.sprint.mopl.content.adapter.web.dto.request.ContentSearchRequest;
import com.sprint.mopl.content.domain.Content;
import com.sprint.mopl.global.type.ContentType;
import com.sprint.mopl.global.type.SortDirection;
import java.util.List;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class ContentQuerydslRepositoryImpl implements ContentQuerydslRepository {

    private final JPAQueryFactory jpaQueryFactory;

    @Override
    public List<Content> search(ContentSearchRequest request) {
        return jpaQueryFactory
                .selectFrom(content)
                .where(
                        content.deletedAt.isNull(),
                        typeEqual(request.typeEqual()),
                        keywordLike(request.keywordLike()),
                        tagsIn(request.tagsIn()))
                .orderBy(orderBy(request))
                .limit(request.limit() + 1)
                .fetch();
    }

    @Override
    public long searchContent(ContentSearchRequest request) {
        Long count =
                jpaQueryFactory
                        .select(content.count())
                        .from(content)
                        .where(
                                content.deletedAt.isNull(),
                                typeEqual(request.typeEqual()),
                                keywordLike(request.keywordLike()),
                                tagsIn(request.tagsIn()))
                        .fetchOne();
        return count == null ? 0 : count;
    }

    private BooleanExpression typeEqual(ContentType type) {
        return type == null ? null : content.type.eq(type);
    }

    private BooleanExpression keywordLike(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        return content.title
                .containsIgnoreCase(keyword)
                .or(content.description.containsIgnoreCase(keyword));
    }

    private BooleanExpression tagsIn(List<String> tags) {
        if (tags == null || tags.isEmpty()) {
            return null;
        }
        return content.tags.any().in(tags);
    }

    private OrderSpecifier<?>[] orderBy(ContentSearchRequest request) {
        ComparableExpressionBase<?> column =
                switch (request.sortBy()) {
                    case "createdAt" -> content.createdAt;
                    case "watcherCount" -> content.watcherCount;
                    case "rate" -> content.averageRating;
                    default ->
                            throw new IllegalArgumentException("지원하지 않는 정렬: " + request.sortBy());
                };

        boolean ascending = request.sortDirection() == SortDirection.ASCENDING;
        return new OrderSpecifier<?>[] {
            ascending ? column.asc() : column.desc(),
            ascending ? content.id.asc() : content.id.desc()
        };
    }
}
