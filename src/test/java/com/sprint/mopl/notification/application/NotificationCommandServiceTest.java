package com.sprint.mopl.notification.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.notification.adapter.persistence.NotificationJpaRepository;
import com.sprint.mopl.notification.adapter.persistence.NotificationReceiverJpaRepository;
import com.sprint.mopl.notification.adapter.web.dto.response.NotificationDto;
import com.sprint.mopl.notification.application.provided.sse.SseEventType;
import com.sprint.mopl.notification.application.provided.sse.SseSendUseCase;
import com.sprint.mopl.notification.domain.Notification;
import com.sprint.mopl.notification.domain.NotificationMessage;
import com.sprint.mopl.notification.domain.exception.NotificationErrorType;
import com.sprint.mopl.user.domain.User;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

class NotificationCommandServiceTest {

    private static final UUID FIRST_CURSOR = new UUID(0L, 0L);
    private static final UUID ACTOR_ID = UUID.randomUUID();
    private static final UUID RECEIVER_ID = UUID.randomUUID();
    private static final NotificationMessage MESSAGE = NotificationMessage.followed(ACTOR_ID, "우디");

    private final NotificationReceiverJpaRepository receiverRepository =
            mock(NotificationReceiverJpaRepository.class);
    private final NotificationWriter writer = mock(NotificationWriter.class);
    private final NotificationJpaRepository notificationRepository =
            mock(NotificationJpaRepository.class);
    private final SseSendUseCase sseSendUseCase = mock(SseSendUseCase.class);
    private final NotificationCommandService service =
            new NotificationCommandService(
                    receiverRepository, writer, notificationRepository, sseSendUseCase);

    @Test
    @DisplayName("본인 행동으로 생긴 알림은 본인에게 보내지 않는다")
    void skipsSelf() {
        service.notifyUser(ACTOR_ID, ACTOR_ID, MESSAGE);

        verify(writer, never()).saveNew(any(), any());
    }

    @Test
    @DisplayName("새로 저장된 알림을 알림 ID와 함께 수신자에게 실시간으로 보낸다")
    void pushesSavedNotification() {
        Notification notification = notificationOf(RECEIVER_ID);
        UUID notificationId = UUID.randomUUID();
        ReflectionTestUtils.setField(notification, "id", notificationId);
        when(writer.saveNew(List.of(RECEIVER_ID), MESSAGE)).thenReturn(List.of(notification));

        service.notifyUser(RECEIVER_ID, ACTOR_ID, MESSAGE);

        verify(sseSendUseCase)
                .send(
                        RECEIVER_ID,
                        SseEventType.NOTIFICATIONS,
                        notificationId,
                        NotificationDto.from(notification));
    }

    @Test
    @DisplayName("이미 받은 알림이라 새로 저장된 것이 없으면 실시간으로도 보내지 않는다")
    void doesNotPushDuplicate() {
        when(writer.saveNew(any(), any())).thenReturn(List.of());

        service.notifyUser(RECEIVER_ID, ACTOR_ID, MESSAGE);

        verifyNoInteractions(sseSendUseCase);
    }

    @Test
    @DisplayName("동시에 저장되어 유니크 제약에 걸리면 한 번 다시 시도한다")
    void retriesOnceOnConflict() {
        when(writer.saveNew(any(), any())).thenThrow(violation("23505")).thenReturn(List.of());

        service.notifyUser(RECEIVER_ID, ACTOR_ID, MESSAGE);

        verify(writer, times(2)).saveNew(List.of(RECEIVER_ID), MESSAGE);
    }

    @Test
    @DisplayName("외래 키 위반처럼 다시 해도 실패할 오류는 재시도하지 않는다")
    void doesNotRetryOtherViolations() {
        when(writer.saveNew(any(), any())).thenThrow(violation("23503"));

        assertThatThrownBy(() -> service.notifyUser(RECEIVER_ID, ACTOR_ID, MESSAGE))
                .isInstanceOf(DataIntegrityViolationException.class);

        verify(writer, times(1)).saveNew(any(), any());
    }

    @Test
    @DisplayName("묶음에 저장할 수 없는 수신자가 있어도 나머지 수신자는 알림을 받는다")
    void savesOthersWhenOneReceiverIsInvalid() {
        UUID deletedUser = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        List<UUID> page = List.of(RECEIVER_ID, deletedUser, other);
        when(receiverRepository.findFollowerIds(eq(ACTOR_ID), eq(FIRST_CURSOR), any()))
                .thenReturn(page);
        when(writer.saveNew(page, MESSAGE)).thenThrow(violation("23503"));
        when(writer.saveNew(List.of(deletedUser), MESSAGE)).thenThrow(violation("23503"));

        service.notifyFollowers(ACTOR_ID, MESSAGE);

        verify(writer).saveNew(List.of(RECEIVER_ID), MESSAGE);
        verify(writer).saveNew(List.of(other), MESSAGE);
    }

    @Test
    @DisplayName("팔로워를 묶음으로 나눠 읽고, 마지막 ID 다음부터 이어서 저장한다")
    void readsNextPageFromLastId() {
        List<UUID> firstPage = randomIds(NotificationCommandService.PAGE_SIZE);
        List<UUID> secondPage = randomIds(3);
        when(receiverRepository.findFollowerIds(eq(ACTOR_ID), eq(FIRST_CURSOR), any()))
                .thenReturn(firstPage);
        when(receiverRepository.findFollowerIds(eq(ACTOR_ID), eq(firstPage.getLast()), any()))
                .thenReturn(secondPage);

        service.notifyFollowers(ACTOR_ID, MESSAGE);

        verify(writer).saveNew(firstPage, MESSAGE);
        verify(writer).saveNew(secondPage, MESSAGE);
    }

    @Test
    @DisplayName("한 묶음 저장이 실패해도 다음 묶음은 저장한다")
    void continuesAfterPageFailure() {
        List<UUID> firstPage = randomIds(NotificationCommandService.PAGE_SIZE);
        List<UUID> secondPage = randomIds(3);
        when(receiverRepository.findFollowerIds(eq(ACTOR_ID), eq(FIRST_CURSOR), any()))
                .thenReturn(firstPage);
        when(receiverRepository.findFollowerIds(eq(ACTOR_ID), eq(firstPage.getLast()), any()))
                .thenReturn(secondPage);
        when(writer.saveNew(firstPage, MESSAGE)).thenThrow(new IllegalStateException("DB 오류"));

        service.notifyFollowers(ACTOR_ID, MESSAGE);

        verify(writer).saveNew(secondPage, MESSAGE);
    }

    @Test
    @DisplayName("소유자가 자기 플레이리스트를 구독했어도 콘텐츠 추가 알림에서 제외한다")
    void excludesActorFromSubscribers() {
        UUID playlistId = UUID.randomUUID();
        when(receiverRepository.findSubscriberIds(eq(playlistId), eq(FIRST_CURSOR), any()))
                .thenReturn(List.of(RECEIVER_ID, ACTOR_ID));

        service.notifySubscribers(playlistId, ACTOR_ID, MESSAGE);

        verify(writer).saveNew(List.of(RECEIVER_ID), MESSAGE);
    }

    @Test
    @DisplayName("본인 알림을 읽음 처리하면 읽은 시각이 기록된다")
    void readMarksOwnNotification() {
        UUID notificationId = UUID.randomUUID();
        Notification notification = notificationOf(RECEIVER_ID);
        when(notificationRepository.findByIdAndReadAtIsNull(notificationId))
                .thenReturn(Optional.of(notification));

        service.read(RECEIVER_ID, notificationId);

        assertThat(notification.getReadAt()).isNotNull();
    }

    @Test
    @DisplayName("없는 알림을 읽음 처리하면 NOTIFICATION_NOT_FOUND 예외가 난다")
    void readFailsWhenNotFound() {
        UUID notificationId = UUID.randomUUID();
        when(notificationRepository.findByIdAndReadAtIsNull(notificationId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.read(RECEIVER_ID, notificationId))
                .isInstanceOf(MoplException.class)
                .hasFieldOrPropertyWithValue(
                        "errorType", NotificationErrorType.NOTIFICATION_NOT_FOUND);
    }

    @Test
    @DisplayName("다른 사용자의 알림은 읽음 처리할 수 없다")
    void readFailsForOthersNotification() {
        UUID notificationId = UUID.randomUUID();
        Notification notification = notificationOf(RECEIVER_ID);
        when(notificationRepository.findByIdAndReadAtIsNull(notificationId))
                .thenReturn(Optional.of(notification));

        assertThatThrownBy(() -> service.read(ACTOR_ID, notificationId))
                .isInstanceOf(MoplException.class)
                .hasFieldOrPropertyWithValue(
                        "errorType", NotificationErrorType.NOTIFICATION_FORBIDDEN);
        assertThat(notification.getReadAt()).isNull();
    }

    private static Notification notificationOf(UUID receiverId) {
        User receiver = BeanUtils.instantiateClass(User.class);
        ReflectionTestUtils.setField(receiver, "id", receiverId);
        return Notification.create(receiver, MESSAGE);
    }

    private static DataIntegrityViolationException violation(String sqlState) {
        return new DataIntegrityViolationException("제약 위반", new SQLException("제약 위반", sqlState));
    }

    private static List<UUID> randomIds(int size) {
        return Stream.generate(UUID::randomUUID).limit(size).toList();
    }
}
