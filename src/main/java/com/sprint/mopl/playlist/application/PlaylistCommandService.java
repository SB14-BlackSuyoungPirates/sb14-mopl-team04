package com.sprint.mopl.playlist.application;

import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.playlist.adapter.persistence.PlaylistContentJpaRepository;
import com.sprint.mopl.playlist.adapter.persistence.PlaylistJpaRepository;
import com.sprint.mopl.playlist.adapter.persistence.SubscriptionJpaRepository;
import com.sprint.mopl.playlist.adapter.web.dto.request.PlaylistCreateRequest;
import com.sprint.mopl.playlist.adapter.web.dto.request.PlaylistUpdateRequest;
import com.sprint.mopl.playlist.adapter.web.dto.response.PlaylistDto;
import com.sprint.mopl.playlist.application.event.PlaylistCreatedEvent;
import com.sprint.mopl.playlist.application.provided.command.PlaylistCommandUseCase;
import com.sprint.mopl.playlist.domain.Playlist;
import com.sprint.mopl.playlist.domain.exception.PlaylistErrorType;
import com.sprint.mopl.user.application.provided.UserUseCase;
import com.sprint.mopl.user.domain.User;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class PlaylistCommandService implements PlaylistCommandUseCase {

    private final PlaylistJpaRepository playlistJpaRepository;
    private final PlaylistContentJpaRepository playlistContentJpaRepository;
    private final SubscriptionJpaRepository subscriptionJpaRepository;
    private final PlaylistDtoAssembler playlistDtoAssembler;
    private final UserUseCase userUseCase;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    public PlaylistDto create(UUID currentUserId, PlaylistCreateRequest request) {
        User owner = userUseCase.getUser(currentUserId);
        Playlist playlist =
                playlistJpaRepository.saveAndFlush(
                        Playlist.create(owner, request.title(), request.description()));
        eventPublisher.publishEvent(
                new PlaylistCreatedEvent(
                        playlist.getId(), playlist.getTitle(), owner.getId(), owner.getName()));
        return playlistDtoAssembler.toDto(playlist, currentUserId);
    }

    @Override
    public PlaylistDto update(UUID currentUserId, UUID playlistId, PlaylistUpdateRequest request) {
        Playlist playlist = findPlaylistOrThrow(playlistId);
        playlist.validateOwner(currentUserId);
        playlist.update(request.title(), request.description());
        playlistJpaRepository.flush();
        return playlistDtoAssembler.toDto(playlist, currentUserId);
    }

    @Override
    public void delete(UUID currentUserId, UUID playlistId) {
        Playlist playlist = findPlaylistOrThrow(playlistId);
        playlist.validateOwner(currentUserId);
        playlistContentJpaRepository.deleteAllByPlaylistId(playlistId);
        subscriptionJpaRepository.deleteAllByPlaylistId(playlistId);
        playlistJpaRepository.deleteById(playlistId);
    }

    private Playlist findPlaylistOrThrow(UUID playlistId) {
        return playlistJpaRepository
                .findByIdForUpdate(playlistId)
                .orElseThrow(() ->
                        new MoplException(
                                PlaylistErrorType.PLAYLIST_NOT_FOUND,
                                Map.of("playlistId", String.valueOf(playlistId))));
    }
}
