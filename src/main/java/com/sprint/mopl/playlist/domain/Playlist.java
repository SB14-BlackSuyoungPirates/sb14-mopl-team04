package com.sprint.mopl.playlist.domain;

import com.sprint.mopl.global.entity.BaseUpdatableEntity;
import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.global.exception.errortype.CommonErrorType;
import com.sprint.mopl.playlist.domain.exception.PlaylistErrorType;
import com.sprint.mopl.user.domain.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.Map;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.DynamicUpdate;

@Entity
@DynamicUpdate
@Table(name = "playlists")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Playlist extends BaseUpdatableEntity {

    private static final int MAX_TITLE_LENGTH = 100;
    private static final int MAX_DESCRIPTION_LENGTH = 500;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", nullable = false, updatable = false)
    private User owner;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, length = 500)
    private String description;

    @Column(nullable = false)
    private long subscriberCount;

    public static Playlist create(User owner, String title, String description) {
        if (owner == null) {
            throw new MoplException(
                    CommonErrorType.INVALID_REQUEST, Map.of("owner", "플레이리스트 소유자가 필요합니다"));
        }
        Playlist playlist = new Playlist();
        playlist.owner = owner;
        playlist.title = validateText(title, "title", MAX_TITLE_LENGTH);
        playlist.description = validateText(description, "description", MAX_DESCRIPTION_LENGTH);
        playlist.subscriberCount = 0L;
        return playlist;
    }

    public void update(String title, String description) {
        if (title != null) {
            this.title = validateText(title, "title", MAX_TITLE_LENGTH);
        }
        if (description != null) {
            this.description = validateText(description, "description", MAX_DESCRIPTION_LENGTH);
        }
    }

    public void validateOwner(UUID userId) {
        if (userId == null || !userId.equals(owner.getId())) {
            throw new MoplException(
                    PlaylistErrorType.PLAYLIST_FORBIDDEN,
                    Map.of("playlistId", String.valueOf(getId())));
        }
    }

    private static String validateText(String value, String field, int maxLength) {
        if (value == null || value.indexOf('\0') >= 0) {
            throw new MoplException(
                    CommonErrorType.INVALID_REQUEST, Map.of(field, field + " 값이 유효하지 않습니다"));
        }
        String trimmed = value.trim();
        if (trimmed.isBlank()) {
            throw new MoplException(
                    CommonErrorType.INVALID_REQUEST, Map.of(field, field + " 값은 비어 있을 수 없습니다"));
        }
        if (trimmed.length() > maxLength) {
            throw new MoplException(
                    CommonErrorType.INVALID_REQUEST,
                    Map.of(field, field + " 길이는 " + maxLength + "자를 초과할 수 없습니다"));
        }
        return trimmed;
    }
}
