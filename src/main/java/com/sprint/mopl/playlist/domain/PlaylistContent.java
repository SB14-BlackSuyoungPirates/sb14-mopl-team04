package com.sprint.mopl.playlist.domain;

import com.sprint.mopl.content.domain.Content;
import com.sprint.mopl.global.entity.BaseEntity;
import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.global.exception.errortype.CommonErrorType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.Map;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(
        name = "playlist_contents",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uq_playlist_contents",
                        columnNames = {"playlist_id", "content_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PlaylistContent extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "playlist_id", nullable = false, updatable = false)
    private Playlist playlist;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "content_id", nullable = false, updatable = false)
    private Content content;

    public static PlaylistContent of(Playlist playlist, Content content) {
        if (playlist == null) {
            throw new MoplException(
                    CommonErrorType.INVALID_REQUEST, Map.of("playlist", "플레이리스트가 필요합니다"));
        }
        if (content == null) {
            throw new MoplException(
                    CommonErrorType.INVALID_REQUEST, Map.of("content", "콘텐츠가 필요합니다"));
        }
        PlaylistContent mapping = new PlaylistContent();
        mapping.playlist = playlist;
        mapping.content = content;
        return mapping;
    }
}
