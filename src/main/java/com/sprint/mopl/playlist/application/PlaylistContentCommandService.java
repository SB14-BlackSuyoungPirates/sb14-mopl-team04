package com.sprint.mopl.playlist.application;

import com.sprint.mopl.content.adapter.web.dto.response.ContentDto;
import com.sprint.mopl.content.application.provided.ContentUseCase;
import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.playlist.adapter.persistence.PlaylistContentJpaRepository;
import com.sprint.mopl.playlist.adapter.persistence.PlaylistJpaRepository;
import com.sprint.mopl.playlist.application.event.PlaylistContentAddedEvent;
import com.sprint.mopl.playlist.application.provided.command.PlaylistContentCommandUseCase;
import com.sprint.mopl.playlist.application.required.PlaylistContentRefReader;
import com.sprint.mopl.playlist.domain.Playlist;
import com.sprint.mopl.playlist.domain.PlaylistContent;
import com.sprint.mopl.playlist.domain.exception.PlaylistErrorType;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class PlaylistContentCommandService implements PlaylistContentCommandUseCase {

    private final PlaylistJpaRepository playlistJpaRepository;
    private final PlaylistContentJpaRepository playlistContentJpaRepository;
    private final PlaylistContentRefReader playlistContentRefReader;
    private final ContentUseCase contentUseCase;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    public void addContent(UUID currentUserId, UUID playlistId, UUID contentId) {
        Playlist playlist = findPlaylistForUpdate(playlistId);
        playlist.validateOwner(currentUserId);

        ContentDto content = contentUseCase.find(contentId);

        if (playlistContentJpaRepository.existsByPlaylistIdAndContentId(playlistId, contentId)) {
            throw new MoplException(
                    PlaylistErrorType.PLAYLIST_CONTENT_ALREADY_EXISTS,
                    Map.of("contentId", String.valueOf(contentId)));
        }

        playlistContentJpaRepository.save(
                PlaylistContent.of(playlist, playlistContentRefReader.getReferenceById(contentId)));

        eventPublisher.publishEvent(
                new PlaylistContentAddedEvent(
                        playlist.getId(),
                        playlist.getTitle(),
                        playlist.getOwner().getId(),
                        contentId,
                        content.title()));
    }

    @Override
    public void removeContent(UUID currentUserId, UUID playlistId, UUID contentId) {
        Playlist playlist = findPlaylistForUpdate(playlistId);
        playlist.validateOwner(currentUserId);

        int deleted =
                playlistContentJpaRepository.deleteByPlaylistIdAndContentId(playlistId, contentId);
        if (deleted == 0) {
            throw new MoplException(
                    PlaylistErrorType.PLAYLIST_CONTENT_NOT_FOUND,
                    Map.of("contentId", String.valueOf(contentId)));
        }
    }

    private Playlist findPlaylistForUpdate(UUID playlistId) {
        return playlistJpaRepository
                .findByIdForUpdate(playlistId)
                .orElseThrow(() ->
                        new MoplException(
                                PlaylistErrorType.PLAYLIST_NOT_FOUND,
                                Map.of("playlistId", String.valueOf(playlistId))));
    }
}
