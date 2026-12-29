package com.sprint.mopl.content.adapter.persistence;

import static com.sprint.mopl.content.domain.QContent.content;

import com.querydsl.core.types.Expression;
import com.querydsl.core.types.Ops;
import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.ComparableExpressionBase;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.jpa.impl.JPAQueryFactory;
import com.sprint.mopl.content.adapter.web.dto.request.ContentSearchRequest;
import com.sprint.mopl.content.domain.Content;
import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.global.exception.errortype.CommonErrorType;
import com.sprint.mopl.global.type.ContentType;
import com.sprint.mopl.global.type.SortDirection;
import java.time.Instant;
import java.time.format.DateTimeParseException;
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
                        tagsIn(request.tagsIn()),
                        cursorAfter(request))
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

    private BooleanExpression cursorAfter(ContentSearchRequest request) {
        if (request.cursor() == null || request.idAfter() == null) {
            return null;
        }
        String cursor = request.cursor();

        try {
            return switch (request.sortBy()) {
                case "createdAt" -> after(content.createdAt, Instant.parse(cursor), request);
                case "watcherCount" -> after(content.watcherCount, Long.valueOf(cursor), request);
                case "rate" -> after(content.averageRating, parseRate(cursor), request);
                default -> throw new IllegalArgumentException("지원하지 않는 정렬: " + request.sortBy());
            };
        } catch (DateTimeParseException | NumberFormatException e) {
            throw new MoplException(CommonErrorType.INVALID_REQUEST, e);
        }
    }

    private BooleanExpression after(
            Expression<?> column, Object value, ContentSearchRequest request) {
        boolean ascending = request.sortDirection() == SortDirection.ASCENDING;
        Expression<?> cursor = Expressions.constant(value);

        BooleanExpression beyond =
                Expressions.booleanOperation(ascending ? Ops.GT : Ops.LT, column, cursor);
        BooleanExpression same = Expressions.booleanOperation(Ops.EQ, column, cursor);
        BooleanExpression nextId =
                ascending ? content.id.gt(request.idAfter()) : content.id.lt(request.idAfter());

        return beyond.or(same.and(nextId));
    }

    private Double parseRate(String cursor) {
        double value = Double.parseDouble(cursor);
        if (!Double.isFinite(value)) {
            throw new NumberFormatException("유한한 숫자가 아닌 평점 커서: " + cursor);
        }
        return value;
    }
}
