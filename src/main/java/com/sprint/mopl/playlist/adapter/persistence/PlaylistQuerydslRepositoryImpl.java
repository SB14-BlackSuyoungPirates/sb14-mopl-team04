package com.sprint.mopl.playlist.adapter.persistence;

import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.JPAExpressions;
import com.querydsl.jpa.impl.JPAQueryFactory;
import com.sprint.mopl.global.type.SortDirection;
import com.sprint.mopl.playlist.adapter.web.dto.request.PlaylistListRequest;
import com.sprint.mopl.playlist.domain.Playlist;
import com.sprint.mopl.playlist.domain.QPlaylist;
import com.sprint.mopl.playlist.domain.QSubscription;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class PlaylistQuerydslRepositoryImpl implements PlaylistQuerydslRepository {

    private final JPAQueryFactory jpaQueryFactory;

    @Override
    public List<Playlist> findPageByFilter(
            String keywordLike,
            UUID ownerIdEqual,
            UUID subscriberIdEqual,
            String sortBy,
            Instant cursorUpdatedAt,
            Long cursorSubscriberCount,
            UUID idAfter,
            int limit,
            SortDirection sortDirection) {
        QPlaylist playlist = QPlaylist.playlist;

        return jpaQueryFactory
                .selectFrom(playlist)
                .join(playlist.owner)
                .fetchJoin()
                .where(
                        keywordCondition(playlist, keywordLike),
                        ownerCondition(playlist, ownerIdEqual),
                        subscriberCondition(playlist, subscriberIdEqual),
                        cursorCondition(
                                playlist,
                                sortBy,
                                cursorUpdatedAt,
                                cursorSubscriberCount,
                                idAfter,
                                sortDirection))
                .orderBy(orderSpecifiers(playlist, sortBy, sortDirection))
                .limit(limit + 1L)
                .fetch();
    }

    @Override
    public long countByFilter(String keywordLike, UUID ownerIdEqual, UUID subscriberIdEqual) {
        QPlaylist playlist = QPlaylist.playlist;

        Long count =
                jpaQueryFactory
                        .select(playlist.count())
                        .from(playlist)
                        .where(
                                keywordCondition(playlist, keywordLike),
                                ownerCondition(playlist, ownerIdEqual),
                                subscriberCondition(playlist, subscriberIdEqual))
                        .fetchOne();
        return count != null ? count : 0L;
    }

    private BooleanExpression keywordCondition(QPlaylist playlist, String keywordLike) {
        if (keywordLike == null) {
            return null;
        }
        return playlist.title
                .containsIgnoreCase(keywordLike)
                .or(playlist.description.containsIgnoreCase(keywordLike));
    }

    private BooleanExpression ownerCondition(QPlaylist playlist, UUID ownerIdEqual) {
        return ownerIdEqual == null ? null : playlist.owner.id.eq(ownerIdEqual);
    }

    private BooleanExpression subscriberCondition(QPlaylist playlist, UUID subscriberIdEqual) {
        if (subscriberIdEqual == null) {
            return null;
        }
        QSubscription subscription = QSubscription.subscription;
        return JPAExpressions.selectOne()
                .from(subscription)
                .where(
                        subscription.playlist.id.eq(playlist.id),
                        subscription.user.id.eq(subscriberIdEqual))
                .exists();
    }

    private BooleanExpression cursorCondition(
            QPlaylist playlist,
            String sortBy,
            Instant cursorUpdatedAt,
            Long cursorSubscriberCount,
            UUID idAfter,
            SortDirection sortDirection) {
        if (PlaylistListRequest.SORT_BY_SUBSCRIBE_COUNT.equals(sortBy)) {
            if (cursorSubscriberCount == null) {
                return null;
            }
            if (sortDirection == SortDirection.ASCENDING) {
                if (idAfter == null) {
                    return playlist.subscriberCount.gt(cursorSubscriberCount);
                }
                return playlist.subscriberCount
                        .gt(cursorSubscriberCount)
                        .or(
                                playlist.subscriberCount
                                        .eq(cursorSubscriberCount)
                                        .and(playlist.id.gt(idAfter)));
            }
            if (idAfter == null) {
                return playlist.subscriberCount.lt(cursorSubscriberCount);
            }
            return playlist.subscriberCount
                    .lt(cursorSubscriberCount)
                    .or(
                            playlist.subscriberCount
                                    .eq(cursorSubscriberCount)
                                    .and(playlist.id.lt(idAfter)));
        }

        if (cursorUpdatedAt == null) {
            return null;
        }
        if (sortDirection == SortDirection.ASCENDING) {
            if (idAfter == null) {
                return playlist.updatedAt.gt(cursorUpdatedAt);
            }
            return playlist.updatedAt
                    .gt(cursorUpdatedAt)
                    .or(playlist.updatedAt.eq(cursorUpdatedAt).and(playlist.id.gt(idAfter)));
        }
        if (idAfter == null) {
            return playlist.updatedAt.lt(cursorUpdatedAt);
        }
        return playlist.updatedAt
                .lt(cursorUpdatedAt)
                .or(playlist.updatedAt.eq(cursorUpdatedAt).and(playlist.id.lt(idAfter)));
    }

    private OrderSpecifier<?>[] orderSpecifiers(
            QPlaylist playlist, String sortBy, SortDirection sortDirection) {
        boolean asc = sortDirection == SortDirection.ASCENDING;
        if (PlaylistListRequest.SORT_BY_SUBSCRIBE_COUNT.equals(sortBy)) {
            return asc
                    ? new OrderSpecifier<?>[] {playlist.subscriberCount.asc(), playlist.id.asc()}
                    : new OrderSpecifier<?>[] {playlist.subscriberCount.desc(), playlist.id.desc()};
        }
        return asc
                ? new OrderSpecifier<?>[] {playlist.updatedAt.asc(), playlist.id.asc()}
                : new OrderSpecifier<?>[] {playlist.updatedAt.desc(), playlist.id.desc()};
    }
}
