package com.sprint.mopl.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sprint.mopl.global.type.NotificationLevel;
import com.sprint.mopl.global.type.Role;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NotificationMessageTest {

    private static final UUID ID_A = UUID.randomUUID();
    private static final UUID ID_B = UUID.randomUUID();

    @Test
    @DisplayName("권한 변경은 WARNING, 나머지는 INFO 레벨이다")
    void levels() {
        assertThat(NotificationMessage.roleChanged(ID_A, Role.USER, Role.ADMIN).level())
                .isEqualTo(NotificationLevel.WARNING);
        assertThat(NotificationMessage.followed(ID_A, "우디").level())
                .isEqualTo(NotificationLevel.INFO);
    }

    @Test
    @DisplayName("같은 콘텐츠 시청은 한국 날짜 기준으로 같은 날이면 eventId가 같고, 날이 바뀌면 달라진다")
    void watchingIsDeduplicatedPerDay() {
        String night = watchingAt("2026-12-22T14:59:59Z"); // 한국 시간 22일 23:59
        String sameDay = watchingAt("2026-12-21T15:00:00Z"); // 한국 시간 22일 00:00
        String nextDay = watchingAt("2026-12-22T15:00:00Z"); // 한국 시간 23일 00:00

        assertThat(sameDay).isEqualTo(night);
        assertThat(nextDay).isNotEqualTo(night);
    }

    @Test
    @DisplayName("모든 알림의 eventId는 컬럼 길이(100자)를, 제목은 최대 길이 이름에서도 255자를 넘지 않는다")
    void fitsColumnLength() {
        String longName = "가".repeat(50);
        String longTitle = "나".repeat(255);

        // 길이를 넘으면 생성자에서 예외가 나므로 만들어지는 것 자체가 검증
        List<NotificationMessage> messages =
                List.of(
                        NotificationMessage.roleChanged(ID_A, Role.USER, Role.ADMIN),
                        NotificationMessage.playlistSubscribed(ID_A, longTitle, ID_B, longName),
                        NotificationMessage.playlistContentAdded(ID_A, longTitle, ID_B, longTitle),
                        NotificationMessage.playlistCreated(ID_A, longTitle, longName),
                        NotificationMessage.watchingStarted(
                                ID_A, longName, ID_B, longTitle, Instant.now()),
                        NotificationMessage.followed(ID_A, longName),
                        NotificationMessage.directMessage(ID_A, longName, "안녕"));

        assertThat(messages).extracting(NotificationMessage::eventId).doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("eventId가 없으면 중복을 막을 수 없으므로 만들 수 없다")
    void requiresEventId() {
        assertThatThrownBy(() -> new NotificationMessage("제목", "내용", NotificationLevel.INFO, " "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static String watchingAt(String startedAt) {
        return NotificationMessage.watchingStarted(
                        ID_A, "우디", ID_B, "토이 스토리", Instant.parse(startedAt))
                .eventId();
    }
}
