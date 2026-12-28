package com.sprint.mopl.notification.domain;

import com.sprint.mopl.global.type.NotificationLevel;
import com.sprint.mopl.global.type.Role;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

// 알림 한 종류의 문구·레벨·중복 기준(eventId)을 한곳에서 관리 — 문구를 바꿀 때는 이 파일만 고치면 됨
// eventId가 같으면 같은 수신자에게 두 번 저장되지 않음 (uq_notifications_event)
public record NotificationMessage(
        String title, String content, NotificationLevel level, String eventId) {

    private static final int MAX_TITLE_LENGTH = 255; // notifications.title 길이
    private static final int MAX_EVENT_ID_LENGTH = 100; // notifications.event_id 길이
    private static final ZoneId SERVICE_ZONE = ZoneId.of("Asia/Seoul"); // 서버(UTC)와 무관하게 한국 날짜로 계산

    public NotificationMessage {
        requireText(title, "title");
        requireText(content, "content");
        requireText(eventId, "eventId");
        if (level == null) {
            throw new IllegalArgumentException("알림 level이 비어 있습니다");
        }
        if (title.length() > MAX_TITLE_LENGTH) {
            throw new IllegalArgumentException("알림 title이 너무 깁니다: " + title.length());
        }
        if (eventId.length() > MAX_EVENT_ID_LENGTH) {
            throw new IllegalArgumentException("알림 eventId가 너무 깁니다: " + eventId.length());
        }
    }

    // 권한 변경: 변경할 때마다 알림. 강제 로그아웃이 뒤따르므로 WARNING
    public static NotificationMessage roleChanged(UUID changeId, Role previousRole, Role newRole) {
        return new NotificationMessage(
                "내 권한이 변경되었어요.",
                "내 권한이 [%s]에서 [%s](으)로 변경되었어요.".formatted(previousRole, newRole),
                NotificationLevel.WARNING,
                "role-changed:" + changeId);
    }

    // 플리 구독: 구독·취소를 반복해도 구독자당 한 번
    public static NotificationMessage playlistSubscribed(
            UUID playlistId, String playlistTitle, UUID subscriberId, String subscriberName) {
        return info(
                "내 플레이리스트에 새 구독자가 생겼어요.",
                "%s님이 '%s' 플레이리스트를 구독했어요.".formatted(subscriberName, playlistTitle),
                "playlist-subscribed:" + playlistId + ":" + subscriberId);
    }

    // 플리 콘텐츠 추가: 같은 콘텐츠를 뺐다 다시 넣어도 한 번
    public static NotificationMessage playlistContentAdded(
            UUID playlistId, String playlistTitle, UUID contentId, String contentTitle) {
        return info(
                "구독 중인 플레이리스트에 콘텐츠가 추가되었어요.",
                "'%s' 플레이리스트에 '%s' 콘텐츠가 추가되었어요.".formatted(playlistTitle, contentTitle),
                "playlist-content:" + playlistId + ":" + contentId);
    }

    // 팔로우 활동(플리 생성): 플레이리스트당 한 번
    public static NotificationMessage playlistCreated(
            UUID playlistId, String playlistTitle, String ownerName) {
        return info(
                "%s님이 새 플레이리스트를 만들었어요.".formatted(ownerName),
                "'%s' 플레이리스트를 확인해 보세요.".formatted(playlistTitle),
                "playlist-created:" + playlistId);
    }

    // 팔로우 활동(시청 시작): 새로고침·재입장이 잦으므로 같은 콘텐츠는 하루에 한 번
    public static NotificationMessage watchingStarted(
            UUID watcherId,
            String watcherName,
            UUID contentId,
            String contentTitle,
            Instant startedAt) {
        LocalDate watchedOn = LocalDate.ofInstant(startedAt, SERVICE_ZONE);
        return info(
                "%s님이 콘텐츠를 시청하고 있어요.".formatted(watcherName),
                "지금 '%s' 콘텐츠를 같이 볼 수 있어요.".formatted(contentTitle),
                "watching:" + watcherId + ":" + contentId + ":" + watchedOn);
    }

    // 팔로우: 팔로우·취소를 반복해도 팔로워당 한 번
    public static NotificationMessage followed(UUID followerId, String followerName) {
        return info(
                "새 팔로워가 생겼어요.",
                "%s님이 나를 팔로우했어요.".formatted(followerName),
                "followed:" + followerId);
    }

    // DM 수신: 메시지마다 알림
    public static NotificationMessage directMessage(
            UUID messageId, String senderName, String messageContent) {
        return info("%s님이 메시지를 보냈어요.".formatted(senderName), messageContent, "dm:" + messageId);
    }

    private static NotificationMessage info(String title, String content, String eventId) {
        return new NotificationMessage(title, content, NotificationLevel.INFO, eventId);
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("알림 " + field + "이(가) 비어 있습니다");
        }
    }
}
