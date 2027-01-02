package com.sprint.mopl.playlist.application.provided.command;

import java.util.UUID;

public interface PlaylistContentCommandUseCase {

    void addContent(UUID currentUserId, UUID playlistId, UUID contentId);

    void removeContent(UUID currentUserId, UUID playlistId, UUID contentId);
}
