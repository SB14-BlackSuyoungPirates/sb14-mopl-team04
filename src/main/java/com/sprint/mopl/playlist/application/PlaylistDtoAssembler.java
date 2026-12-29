package com.sprint.mopl.playlist.application;

import com.sprint.mopl.content.adapter.web.dto.response.ContentSummary;
import com.sprint.mopl.content.domain.Content;
import com.sprint.mopl.playlist.adapter.persistence.PlaylistContentJpaRepository;
import com.sprint.mopl.playlist.adapter.persistence.SubscriptionJpaRepository;
import com.sprint.mopl.playlist.adapter.web.dto.response.PlaylistDto;
import com.sprint.mopl.playlist.domain.Playlist;
import com.sprint.mopl.playlist.domain.PlaylistContent;
import com.sprint.mopl.user.adapter.web.dto.response.UserSummary;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class PlaylistDtoAssembler {

    private final PlaylistContentJpaRepository playlistContentJpaRepository;
    private final SubscriptionJpaRepository subscriptionJpaRepository;

    PlaylistDto toDto(Playlist playlist, UUID currentUserId) {
        return toDtos(List.of(playlist), currentUserId).getFirst();
    }

    List<PlaylistDto> toDtos(List<Playlist> playlists, UUID currentUserId) {
        if (playlists.isEmpty()) {
            return List.of();
        }

        List<UUID> playlistIds = playlists.stream().map(Playlist::getId).toList();

        Map<UUID, List<ContentSummary>> contentsByPlaylistId = new HashMap<>();
        List<PlaylistContent> mappings =
                playlistContentJpaRepository.findAllWithContentAndTagsByPlaylistIdIn(playlistIds);
        for (PlaylistContent mapping : mappings) {
            UUID playlistId = mapping.getPlaylist().getId();
            contentsByPlaylistId
                    .computeIfAbsent(playlistId, key -> new ArrayList<>())
                    .add(toContentSummary(mapping.getContent()));
        }

        Set<UUID> subscribedPlaylistIds =
                currentUserId == null
                        ? Set.of()
                        : new HashSet<>(
                                subscriptionJpaRepository.findSubscribedPlaylistIds(
                                        playlistIds, currentUserId));

        return playlists.stream()
                .map(playlist ->
                        new PlaylistDto(
                                playlist.getId(),
                                UserSummary.from(playlist.getOwner()),
                                playlist.getTitle(),
                                playlist.getDescription(),
                                playlist.getUpdatedAt(),
                                playlist.getSubscriberCount(),
                                subscribedPlaylistIds.contains(playlist.getId()),
                                List.copyOf(
                                        contentsByPlaylistId.getOrDefault(
                                                playlist.getId(), List.of()))))
                .toList();
    }

    private ContentSummary toContentSummary(Content content) {
        List<String> sortedTags = content.getTags().stream().sorted().toList();
        return new ContentSummary(
                content.getId(),
                content.getType(),
                content.getTitle(),
                content.getDescription(),
                content.getThumbnailUrl(),
                sortedTags,
                content.getAverageRating(),
                content.getReviewCount());
    }
}
