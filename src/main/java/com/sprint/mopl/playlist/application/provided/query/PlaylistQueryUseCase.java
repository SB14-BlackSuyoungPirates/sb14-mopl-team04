package com.sprint.mopl.playlist.application.provided.query;

import com.sprint.mopl.global.dto.CursorResponse;
import com.sprint.mopl.playlist.adapter.web.dto.request.PlaylistListRequest;
import com.sprint.mopl.playlist.adapter.web.dto.response.PlaylistDto;
import java.util.UUID;

public interface PlaylistQueryUseCase {

    PlaylistDto getPlaylist(UUID currentUserId, UUID playlistId);

    CursorResponse<PlaylistDto> getPlaylists(UUID currentUserId, PlaylistListRequest request);
}
