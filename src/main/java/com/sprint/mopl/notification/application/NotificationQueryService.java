package com.sprint.mopl.notification.application;

import com.sprint.mopl.global.dto.CursorResponse;
import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.global.exception.errortype.CommonErrorType;
import com.sprint.mopl.notification.adapter.persistence.NotificationJpaRepository;
import com.sprint.mopl.notification.adapter.web.dto.request.NotificationListRequest;
import com.sprint.mopl.notification.adapter.web.dto.response.NotificationDto;
import com.sprint.mopl.notification.application.provided.query.NotificationQueryUseCase;
import com.sprint.mopl.notification.domain.Notification;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NotificationQueryService implements NotificationQueryUseCase {

    private final NotificationJpaRepository notificationJpaRepository;

    @Override
    public CursorResponse<NotificationDto> getList(
            UUID receiverId, NotificationListRequest request) {
        Instant cursor = parseCursor(request);
        int limit = request.limit();

        // 다음 페이지가 있는지 알기 위해 한 개 더 조회
        List<Notification> found =
                notificationJpaRepository.findPage(
                        receiverId, cursor, request.idAfter(), limit + 1, request.sortDirection());
        boolean hasNext = found.size() > limit;
        List<Notification> page = hasNext ? found.subList(0, limit) : found;
        Notification last = hasNext ? page.getLast() : null;

        return new CursorResponse<>(
                page.stream().map(NotificationDto::from).toList(),
                hasNext ? last.getCreatedAt().toString() : null,
                hasNext ? last.getId() : null,
                hasNext,
                notificationJpaRepository.countByReceiverIdAndReadAtIsNull(receiverId),
                request.sortBy(),
                request.sortDirection());
    }

    // cursor(생성 시각)만으로는 같은 시각의 알림을 구분할 수 없어, idAfter와 항상 함께 받아야 함
    private static Instant parseCursor(NotificationListRequest request) {
        boolean hasCursor = StringUtils.hasText(request.cursor());
        if (hasCursor != (request.idAfter() != null)) {
            throw new MoplException(
                    CommonErrorType.INVALID_CURSOR,
                    Map.of("cursor", "cursor와 idAfter는 함께 보내야 합니다"));
        }
        if (!hasCursor) {
            return null;
        }
        try {
            return Instant.parse(request.cursor());
        } catch (DateTimeParseException e) {
            throw new MoplException(
                    CommonErrorType.INVALID_CURSOR, Map.of("cursor", "형식이 올바르지 않습니다"), e);
        }
    }
}
