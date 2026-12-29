package com.sprint.mopl.notification.adapter.persistence;

import static com.sprint.mopl.notification.domain.QNotification.notification;

import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import com.sprint.mopl.global.type.SortDirection;
import com.sprint.mopl.notification.domain.Notification;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class NotificationQuerydslRepositoryImpl implements NotificationQuerydslRepository {

    private final JPAQueryFactory jpaQueryFactory;

    @Override
    public List<Notification> findPage(
            UUID receiverId, Instant cursor, UUID idAfter, int size, SortDirection sortDirection) {
        boolean ascending = sortDirection == SortDirection.ASCENDING;
        return jpaQueryFactory
                .selectFrom(notification)
                .where(
                        notification.receiver.id.eq(receiverId),
                        notification.readAt.isNull(),
                        afterCursor(cursor, idAfter, ascending))
                // 생성 시각이 같은 알림의 순서를 고정하기 위해 id를 보조 정렬로 사용
                .orderBy(
                        ascending ? notification.createdAt.asc() : notification.createdAt.desc(),
                        ascending ? notification.id.asc() : notification.id.desc())
                .limit(size)
                .fetch();
    }

    // null을 반환하면 QueryDSL이 where 조건에서 제외함 (첫 페이지)
    private static BooleanExpression afterCursor(Instant cursor, UUID idAfter, boolean ascending) {
        if (cursor == null) {
            return null;
        }
        BooleanExpression sameTimeNextId =
                notification
                        .createdAt
                        .eq(cursor)
                        .and(ascending ? notification.id.gt(idAfter) : notification.id.lt(idAfter));
        return ascending
                ? notification.createdAt.gt(cursor).or(sameTimeNextId)
                : notification.createdAt.lt(cursor).or(sameTimeNextId);
    }
}
