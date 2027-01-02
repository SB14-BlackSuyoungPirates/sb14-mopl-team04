package com.sprint.mopl.playlist.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sprint.mopl.content.domain.Content;
import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.global.exception.errortype.CommonErrorType;
import com.sprint.mopl.global.type.ContentType;
import com.sprint.mopl.playlist.domain.exception.PlaylistErrorType;
import com.sprint.mopl.user.domain.User;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class PlaylistTest {

    private User userWithId(UUID id, String email, String name) {
        User user = User.createSocial(email, name, null);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    @Test
    @DisplayName("create는 앞뒤 공백을 정리하고 구독자 수 0으로 플레이리스트를 생성한다")
    void create_trimsFieldsAndInitializesSubscriberCount() {
        User owner = userWithId(UUID.randomUUID(), "owner@mopl.test", "작성자");
        String maxTitle = "가".repeat(100);
        String maxDescription = "나".repeat(500);

        Playlist playlist =
                Playlist.create(owner, "  " + maxTitle + "  ", "  " + maxDescription + "  ");

        assertThat(playlist.getOwner()).isSameAs(owner);
        assertThat(playlist.getTitle()).isEqualTo(maxTitle);
        assertThat(playlist.getDescription()).isEqualTo(maxDescription);
        assertThat(playlist.getSubscriberCount()).isZero();
    }

    @Test
    @DisplayName("create는 소유자 누락·공백·길이 초과 시 INVALID_REQUEST를 던진다")
    void create_rejectsInvalidInputs() {
        User owner = userWithId(UUID.randomUUID(), "owner@mopl.test", "작성자");

        assertThatThrownBy(() -> Playlist.create(null, "제목", "설명"))
                .isInstanceOf(MoplException.class)
                .extracting("errorType")
                .isEqualTo(CommonErrorType.INVALID_REQUEST);

        assertThatThrownBy(() -> Playlist.create(owner, "   ", "설명"))
                .isInstanceOf(MoplException.class)
                .extracting("errorType")
                .isEqualTo(CommonErrorType.INVALID_REQUEST);

        assertThatThrownBy(() -> Playlist.create(owner, "제목", null))
                .isInstanceOf(MoplException.class)
                .extracting("errorType")
                .isEqualTo(CommonErrorType.INVALID_REQUEST);

        assertThatThrownBy(() -> Playlist.create(owner, "가".repeat(101), "설명"))
                .isInstanceOf(MoplException.class)
                .extracting("errorType")
                .isEqualTo(CommonErrorType.INVALID_REQUEST);

        assertThatThrownBy(() -> Playlist.create(owner, "제목", "나".repeat(501)))
                .isInstanceOf(MoplException.class)
                .extracting("errorType")
                .isEqualTo(CommonErrorType.INVALID_REQUEST);

        assertThatThrownBy(() -> Playlist.create(owner, "\u0000", "설명"))
                .isInstanceOf(MoplException.class)
                .extracting("errorType")
                .isEqualTo(CommonErrorType.INVALID_REQUEST);

        assertThatThrownBy(() -> Playlist.create(owner, "가\u0000나", "설명"))
                .isInstanceOf(MoplException.class)
                .extracting("errorType")
                .isEqualTo(CommonErrorType.INVALID_REQUEST);

        assertThatThrownBy(() -> Playlist.create(owner, "\u0001", "설명"))
                .isInstanceOf(MoplException.class)
                .extracting("errorType")
                .isEqualTo(CommonErrorType.INVALID_REQUEST);
    }

    @Test
    @DisplayName("update는 null이 아닌 필드만 부분 수정하고 잘못된 값은 거부한다")
    void update_partiallyUpdatesAndValidates() {
        User owner = userWithId(UUID.randomUUID(), "owner@mopl.test", "작성자");
        Playlist playlist = Playlist.create(owner, "원래 제목", "원래 설명");

        playlist.update("  새 제목  ", null);
        assertThat(playlist.getTitle()).isEqualTo("새 제목");
        assertThat(playlist.getDescription()).isEqualTo("원래 설명");

        playlist.update(null, "  새 설명  ");
        assertThat(playlist.getTitle()).isEqualTo("새 제목");
        assertThat(playlist.getDescription()).isEqualTo("새 설명");

        playlist.update(null, null);
        assertThat(playlist.getTitle()).isEqualTo("새 제목");
        assertThat(playlist.getDescription()).isEqualTo("새 설명");

        assertThatThrownBy(() -> playlist.update("   ", null))
                .isInstanceOf(MoplException.class)
                .extracting("errorType")
                .isEqualTo(CommonErrorType.INVALID_REQUEST);

        assertThatThrownBy(() -> playlist.update(null, "나".repeat(501)))
                .isInstanceOf(MoplException.class)
                .extracting("errorType")
                .isEqualTo(CommonErrorType.INVALID_REQUEST);
    }

    @Test
    @DisplayName("validateOwner는 소유자만 통과시키고 타인이나 null은 PLAYLIST_FORBIDDEN을 던진다")
    void validateOwner_allowsOwnerAndRejectsOthers() {
        UUID ownerId = UUID.randomUUID();
        User owner = userWithId(ownerId, "owner@mopl.test", "작성자");
        Playlist playlist = Playlist.create(owner, "제목", "설명");
        ReflectionTestUtils.setField(playlist, "id", UUID.randomUUID());

        assertThatCode(() -> playlist.validateOwner(ownerId)).doesNotThrowAnyException();

        assertThatThrownBy(() -> playlist.validateOwner(UUID.randomUUID()))
                .isInstanceOf(MoplException.class)
                .extracting("errorType")
                .isEqualTo(PlaylistErrorType.PLAYLIST_FORBIDDEN);

        assertThatThrownBy(() -> playlist.validateOwner(null))
                .isInstanceOf(MoplException.class)
                .extracting("errorType")
                .isEqualTo(PlaylistErrorType.PLAYLIST_FORBIDDEN);
    }

    @Test
    @DisplayName("PlaylistContent.of는 플레이리스트와 콘텐츠가 모두 있어야 생성된다")
    void playlistContentOf_validatesNonNull() {
        User owner = userWithId(UUID.randomUUID(), "owner@mopl.test", "작성자");
        Playlist playlist = Playlist.create(owner, "제목", "설명");
        Content content =
                Content.createManual(
                        ContentType.movie,
                        "인터스텔라",
                        "우주 영화",
                        "https://cdn.mopl.test/a.png",
                        Set.of("SF"));

        PlaylistContent mapping = PlaylistContent.of(playlist, content);
        assertThat(mapping.getPlaylist()).isSameAs(playlist);
        assertThat(mapping.getContent()).isSameAs(content);

        assertThatThrownBy(() -> PlaylistContent.of(null, content))
                .isInstanceOf(MoplException.class)
                .extracting("errorType")
                .isEqualTo(CommonErrorType.INVALID_REQUEST);

        assertThatThrownBy(() -> PlaylistContent.of(playlist, null))
                .isInstanceOf(MoplException.class)
                .extracting("errorType")
                .isEqualTo(CommonErrorType.INVALID_REQUEST);
    }
}
