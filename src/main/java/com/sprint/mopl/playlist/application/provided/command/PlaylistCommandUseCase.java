package com.sprint.mopl.playlist.application.provided.command;

import com.sprint.mopl.playlist.adapter.web.dto.request.PlaylistCreateRequest;
import com.sprint.mopl.playlist.adapter.web.dto.request.PlaylistUpdateRequest;
import com.sprint.mopl.playlist.adapter.web.dto.response.PlaylistDto;
import java.util.UUID;

public interface PlaylistCommandUseCase {

    PlaylistDto create(UUID currentUserId, PlaylistCreateRequest request);

    PlaylistDto update(UUID currentUserId, UUID playlistId, PlaylistUpdateRequest request);

    void delete(UUID currentUserId, UUID playlistId);
}
