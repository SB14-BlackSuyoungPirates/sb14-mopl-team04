package com.sprint.mopl.notification.adapter.persistence;

import com.sprint.mopl.global.type.SortDirection;
import com.sprint.mopl.notification.domain.Notification;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface NotificationQuerydslRepository {

    // cursor·idAfter가 null이면 첫 페이지
    List<Notification> findPage(
            UUID receiverId, Instant cursor, UUID idAfter, int size, SortDirection sortDirection);
}
