package com.sprint.mopl.dm.adapter.persistence;

import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import com.sprint.mopl.dm.domain.DirectMessage;
import com.sprint.mopl.dm.domain.QDirectMessage;
import com.sprint.mopl.global.type.SortDirection;
import com.sprint.mopl.user.domain.QUser;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class DirectMessageQuerydslRepositoryImpl implements DirectMessageQuerydslRepository {

    private final JPAQueryFactory jpaQueryFactory;

    @Override
    public List<DirectMessage> findPageByConversation(
            UUID conversationId,
            Instant cursorTime,
            UUID idAfter,
            int limit,
            SortDirection sortDirection) {
        QDirectMessage dm = QDirectMessage.directMessage;
        QUser sender = new QUser("sender");
        QUser receiver = new QUser("receiver");

        return jpaQueryFactory
                .selectFrom(dm)
                .join(dm.sender, sender)
                .fetchJoin()
                .join(dm.receiver, receiver)
                .fetchJoin()
                .where(
                        dm.conversation.id.eq(conversationId),
                        cursorCondition(dm, cursorTime, idAfter, sortDirection))
                .orderBy(orderSpecifiers(dm, sortDirection))
                .limit(limit + 1L)
                .fetch();
    }

    private BooleanExpression cursorCondition(
            QDirectMessage dm, Instant cursorTime, UUID idAfter, SortDirection sortDirection) {
        if (cursorTime == null) {
            return null;
        }
        if (sortDirection == SortDirection.ASCENDING) {
            if (idAfter == null) {
                return dm.createdAt.gt(cursorTime);
            }
            return dm.createdAt
                    .gt(cursorTime)
                    .or(dm.createdAt.eq(cursorTime).and(dm.id.gt(idAfter)));
        }
        if (idAfter == null) {
            return dm.createdAt.lt(cursorTime);
        }
        return dm.createdAt.lt(cursorTime).or(dm.createdAt.eq(cursorTime).and(dm.id.lt(idAfter)));
    }

    private OrderSpecifier<?>[] orderSpecifiers(QDirectMessage dm, SortDirection sortDirection) {
        if (sortDirection == SortDirection.ASCENDING) {
            return new OrderSpecifier<?>[] {dm.createdAt.asc(), dm.id.asc()};
        }
        return new OrderSpecifier<?>[] {dm.createdAt.desc(), dm.id.desc()};
    }
}
