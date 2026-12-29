package com.sprint.mopl.notification.application.provided.command;

import com.sprint.mopl.notification.domain.NotificationMessage;
import java.util.UUID;

// 다른 도메인은 직접 호출하지 말고 이벤트를 발행할 것
// 트랜잭션 안에서 notify* 메서드를 직접 호출하면, 롤백되어도 SSE 알림은 이미 전송될 수 있음
public interface NotificationCommandUseCase {

    // 시스템이 보내는 알림 (행위자 없음)
    void notifyUser(UUID receiverId, NotificationMessage message);

    // 다른 사용자의 행동으로 생긴 알림 (본인 행동이면 만들지 않음)
    void notifyUser(UUID receiverId, UUID actorId, NotificationMessage message);

    // 행위자의 팔로워 전체
    void notifyFollowers(UUID actorId, NotificationMessage message);

    // 플레이리스트 구독자 전체 (행위자 제외)
    void notifySubscribers(UUID playlistId, UUID actorId, NotificationMessage message);

    // 알림 읽음 처리 (읽은 알림은 삭제됨)
    void read(UUID userId, UUID notificationId);
}
