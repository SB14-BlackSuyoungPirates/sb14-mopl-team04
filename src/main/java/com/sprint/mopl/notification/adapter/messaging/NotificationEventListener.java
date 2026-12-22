package com.sprint.mopl.notification.adapter.messaging;

import com.sprint.mopl.dm.application.event.DirectMessageSentEvent;
import com.sprint.mopl.follow.application.event.UserFollowedEvent;
import com.sprint.mopl.global.config.AsyncConfig;
import com.sprint.mopl.notification.application.provided.command.NotificationCommandUseCase;
import com.sprint.mopl.notification.domain.NotificationMessage;
import com.sprint.mopl.playlist.application.event.PlaylistContentAddedEvent;
import com.sprint.mopl.playlist.application.event.PlaylistCreatedEvent;
import com.sprint.mopl.playlist.application.event.PlaylistSubscribedEvent;
import com.sprint.mopl.user.application.event.UserRoleChangedEvent;
import com.sprint.mopl.watch.application.event.WatchingStartedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

// 각 도메인이 발행한 이벤트를 받아 알림으로 저장
// - 원본 트랜잭션이 커밋된 뒤에만 실행 → 롤백된 작업의 알림이 남지 않음
// - 별도 스레드·별도 트랜잭션에서 실행 → 알림이 실패하거나 느려도 원본 기능에 영향 없음
// - fallbackExecution = true: 트랜잭션 없이 발행된 이벤트(예: Redis만 쓰는 시청 세션)도 버리지 않고 처리
@Component
@RequiredArgsConstructor
@Async(AsyncConfig.NOTIFICATION_EXECUTOR)
public class NotificationEventListener {

    private final NotificationCommandUseCase notificationCommandUseCase;

    // 1. 권한 변경
    @TransactionalEventListener(fallbackExecution = true)
    public void onUserRoleChanged(UserRoleChangedEvent event) {
        notificationCommandUseCase.notifyUser(
                event.userId(),
                NotificationMessage.roleChanged(
                        event.eventId(), event.previousRole(), event.newRole()));
    }

    // 2. 내 플레이리스트 구독
    @TransactionalEventListener(fallbackExecution = true)
    public void onPlaylistSubscribed(PlaylistSubscribedEvent event) {
        notificationCommandUseCase.notifyUser(
                event.ownerId(),
                event.subscriberId(),
                NotificationMessage.playlistSubscribed(
                        event.playlistId(),
                        event.playlistTitle(),
                        event.subscriberId(),
                        event.subscriberName()));
    }

    // 3. 구독 중인 플레이리스트에 콘텐츠 추가
    @TransactionalEventListener(fallbackExecution = true)
    public void onPlaylistContentAdded(PlaylistContentAddedEvent event) {
        notificationCommandUseCase.notifySubscribers(
                event.playlistId(),
                event.ownerId(),
                NotificationMessage.playlistContentAdded(
                        event.playlistId(),
                        event.playlistTitle(),
                        event.contentId(),
                        event.contentTitle()));
    }

    // 4-1. 팔로우한 사용자의 활동 — 플레이리스트 생성
    @TransactionalEventListener(fallbackExecution = true)
    public void onPlaylistCreated(PlaylistCreatedEvent event) {
        notificationCommandUseCase.notifyFollowers(
                event.ownerId(),
                NotificationMessage.playlistCreated(
                        event.playlistId(), event.playlistTitle(), event.ownerName()));
    }

    // 4-2. 팔로우한 사용자의 활동 — 실시간 시청 시작
    @TransactionalEventListener(fallbackExecution = true)
    public void onWatchingStarted(WatchingStartedEvent event) {
        notificationCommandUseCase.notifyFollowers(
                event.watcherId(),
                NotificationMessage.watchingStarted(
                        event.watcherId(),
                        event.watcherName(),
                        event.contentId(),
                        event.contentTitle(),
                        event.startedAt()));
    }

    // 5. 다른 사용자가 나를 팔로우
    @TransactionalEventListener(fallbackExecution = true)
    public void onUserFollowed(UserFollowedEvent event) {
        notificationCommandUseCase.notifyUser(
                event.followeeId(),
                event.followerId(),
                NotificationMessage.followed(event.followerId(), event.followerName()));
    }

    // 6. DM 수신
    @TransactionalEventListener(fallbackExecution = true)
    public void onDirectMessageSent(DirectMessageSentEvent event) {
        notificationCommandUseCase.notifyUser(
                event.receiverId(),
                event.senderId(),
                NotificationMessage.directMessage(
                        event.messageId(), event.senderName(), event.content()));
    }
}
