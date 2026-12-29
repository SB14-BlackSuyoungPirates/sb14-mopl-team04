package com.sprint.mopl.playlist.application.event;

import java.util.UUID;

public record PlaylistContentAddedEvent(
        UUID playlistId, String playlistTitle, UUID ownerId, UUID contentId, String contentTitle) {}
