package com.sprint.mopl.notification.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.sprint.mopl.global.dto.CursorResponse;
import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.global.exception.errortype.CommonErrorType;
import com.sprint.mopl.global.type.SortDirection;
import com.sprint.mopl.notification.adapter.persistence.NotificationJpaRepository;
import com.sprint.mopl.notification.adapter.web.dto.request.NotificationListRequest;
import com.sprint.mopl.notification.adapter.web.dto.response.NotificationDto;
import com.sprint.mopl.notification.domain.Notification;
import com.sprint.mopl.notification.domain.NotificationMessage;
import com.sprint.mopl.user.domain.User;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

class NotificationQueryServiceTest {

    private static final UUID RECEIVER_ID = UUID.randomUUID();
    private static final Instant BASE_TIME = Instant.parse("2026-12-28T00:00:00.123456Z");

    private final NotificationJpaRepository repository = mock(NotificationJpaRepository.class);
    private final NotificationQueryService service = new NotificationQueryService(repository);

    @Test
    @DisplayName("limit보다 많이 조회되면 limit개만 돌려주고 마지막 알림을 다음 커서로 준다")
    void returnsNextCursorWhenMoreExists() {
        Notification first = notificationAt(BASE_TIME.plusSeconds(2));
        Notification second = notificationAt(BASE_TIME.plusSeconds(1));
        Notification extra = notificationAt(BASE_TIME);
        when(repository.findPage(RECEIVER_ID, null, null, 3, SortDirection.DESCENDING))
                .thenReturn(List.of(first, second, extra));
        when(repository.countByReceiverIdAndReadAtIsNull(RECEIVER_ID)).thenReturn(5L);

        CursorResponse<NotificationDto> response =
                service.getList(RECEIVER_ID, request(null, null, 2));

        assertThat(response.data())
                .extracting(NotificationDto::id)
                .containsExactly(first.getId(), second.getId());
        assertThat(response.hasNext()).isTrue();
        assertThat(response.nextCursor()).isEqualTo(second.getCreatedAt().toString());
        assertThat(response.nextIdAfter()).isEqualTo(second.getId());
        assertThat(response.totalCount()).isEqualTo(5L);
    }

    @Test
    @DisplayName("마지막 페이지면 다음 커서가 null이고, 받은 커서를 그대로 조회 조건에 쓴다")
    void returnsNullCursorOnLastPage() {
        UUID idAfter = UUID.randomUUID();
        when(repository.findPage(RECEIVER_ID, BASE_TIME, idAfter, 3, SortDirection.DESCENDING))
                .thenReturn(List.of(notificationAt(BASE_TIME.minusSeconds(1))));

        CursorResponse<NotificationDto> response =
                service.getList(RECEIVER_ID, request(BASE_TIME.toString(), idAfter, 2));

        assertThat(response.data()).hasSize(1);
        assertThat(response.hasNext()).isFalse();
        assertThat(response.nextCursor()).isNull();
        assertThat(response.nextIdAfter()).isNull();
        verify(repository).findPage(RECEIVER_ID, BASE_TIME, idAfter, 3, SortDirection.DESCENDING);
    }

    @Test
    @DisplayName("커서 형식이 잘못되었거나 cursor·idAfter 중 하나만 오면 INVALID_CURSOR 예외가 난다")
    void rejectsInvalidCursor() {
        assertInvalidCursor(request("어제", UUID.randomUUID(), 2));
        assertInvalidCursor(request(BASE_TIME.toString(), null, 2));
        assertInvalidCursor(request(null, UUID.randomUUID(), 2));
        verifyNoInteractions(repository);
    }

    private void assertInvalidCursor(NotificationListRequest request) {
        assertThatThrownBy(() -> service.getList(RECEIVER_ID, request))
                .isInstanceOf(MoplException.class)
                .hasFieldOrPropertyWithValue("errorType", CommonErrorType.INVALID_CURSOR);
    }

    private static NotificationListRequest request(String cursor, UUID idAfter, int limit) {
        return new NotificationListRequest(
                cursor, idAfter, limit, SortDirection.DESCENDING, "createdAt");
    }

    private static Notification notificationAt(Instant createdAt) {
        User receiver = BeanUtils.instantiateClass(User.class);
        ReflectionTestUtils.setField(receiver, "id", RECEIVER_ID);
        Notification notification =
                Notification.create(
                        receiver, NotificationMessage.followed(UUID.randomUUID(), "우디"));
        ReflectionTestUtils.setField(notification, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(notification, "createdAt", createdAt);
        return notification;
    }
}
