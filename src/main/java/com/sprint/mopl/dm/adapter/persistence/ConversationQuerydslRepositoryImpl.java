package com.sprint.mopl.dm.adapter.persistence;

import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import com.sprint.mopl.dm.domain.Conversation;
import com.sprint.mopl.dm.domain.QConversation;
import com.sprint.mopl.global.type.SortDirection;
import com.sprint.mopl.user.domain.QUser;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class ConversationQuerydslRepositoryImpl implements ConversationQuerydslRepository {

    private final JPAQueryFactory jpaQueryFactory;

    @Override
    public List<Conversation> findPageByUser(
            UUID currentUserId,
            String keywordLike,
            Instant cursorTime,
            UUID idAfter,
            int limit,
            SortDirection sortDirection) {
        QConversation conversation = QConversation.conversation;
        QUser user1 = new QUser("user1");
        QUser user2 = new QUser("user2");

        return jpaQueryFactory
                .selectFrom(conversation)
                .join(conversation.user1, user1)
                .fetchJoin()
                .join(conversation.user2, user2)
                .fetchJoin()
                .where(
                        participantAndKeywordCondition(
                                conversation, user1, user2, currentUserId, keywordLike),
                        cursorCondition(conversation, cursorTime, idAfter, sortDirection))
                .orderBy(orderSpecifiers(conversation, sortDirection))
                .limit(limit + 1L)
                .fetch();
    }

    @Override
    public long countByUser(UUID currentUserId, String keywordLike) {
        QConversation conversation = QConversation.conversation;
        QUser user1 = new QUser("user1");
        QUser user2 = new QUser("user2");

        Long count =
                jpaQueryFactory
                        .select(conversation.count())
                        .from(conversation)
                        .join(conversation.user1, user1)
                        .join(conversation.user2, user2)
                        .where(
                                participantAndKeywordCondition(
                                        conversation, user1, user2, currentUserId, keywordLike))
                        .fetchOne();
        return count != null ? count : 0L;
    }

    private BooleanExpression participantAndKeywordCondition(
            QConversation conversation,
            QUser user1,
            QUser user2,
            UUID currentUserId,
            String keywordLike) {
        if (keywordLike == null) {
            return conversation
                    .user1
                    .id
                    .eq(currentUserId)
                    .or(conversation.user2.id.eq(currentUserId));
        }

        BooleanExpression meAsUser1 =
                conversation
                        .user1
                        .id
                        .eq(currentUserId)
                        .and(
                                user2.name
                                        .containsIgnoreCase(keywordLike)
                                        .or(user2.email.containsIgnoreCase(keywordLike)));
        BooleanExpression meAsUser2 =
                conversation
                        .user2
                        .id
                        .eq(currentUserId)
                        .and(
                                user1.name
                                        .containsIgnoreCase(keywordLike)
                                        .or(user1.email.containsIgnoreCase(keywordLike)));
        return meAsUser1.or(meAsUser2);
    }

    private BooleanExpression cursorCondition(
            QConversation conversation,
            Instant cursorTime,
            UUID idAfter,
            SortDirection sortDirection) {
        if (cursorTime == null) {
            return null;
        }
        if (sortDirection == SortDirection.ASCENDING) {
            if (idAfter == null) {
                return conversation.createdAt.gt(cursorTime);
            }
            return conversation
                    .createdAt
                    .gt(cursorTime)
                    .or(conversation.createdAt.eq(cursorTime).and(conversation.id.gt(idAfter)));
        }
        if (idAfter == null) {
            return conversation.createdAt.lt(cursorTime);
        }
        return conversation
                .createdAt
                .lt(cursorTime)
                .or(conversation.createdAt.eq(cursorTime).and(conversation.id.lt(idAfter)));
    }

    private OrderSpecifier<?>[] orderSpecifiers(
            QConversation conversation, SortDirection sortDirection) {
        if (sortDirection == SortDirection.ASCENDING) {
            return new OrderSpecifier<?>[] {conversation.createdAt.asc(), conversation.id.asc()};
        }
        return new OrderSpecifier<?>[] {conversation.createdAt.desc(), conversation.id.desc()};
    }
}
