package com.sprint.mopl.playlist.adapter.persistence;

import com.sprint.mopl.global.type.SortDirection;
import com.sprint.mopl.playlist.domain.Playlist;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface PlaylistQuerydslRepository {

    List<Playlist> findPageByFilter(
            String keywordLike,
            UUID ownerIdEqual,
            UUID subscriberIdEqual,
            String sortBy,
            Instant cursorUpdatedAt,
            Long cursorSubscriberCount,
            UUID idAfter,
            int limit,
            SortDirection sortDirection);

    long countByFilter(String keywordLike, UUID ownerIdEqual, UUID subscriberIdEqual);
}
