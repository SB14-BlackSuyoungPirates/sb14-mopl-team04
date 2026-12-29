package com.sprint.mopl.playlist.application.event;

import java.util.UUID;

public record PlaylistCreatedEvent(
        UUID playlistId, String playlistTitle, UUID ownerId, String ownerName) {}
