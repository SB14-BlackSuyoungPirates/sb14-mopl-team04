package com.sprint.mopl.playlist.application.event;

import java.util.UUID;

public record PlaylistSubscribedEvent(
        UUID playlistId,
        String playlistTitle,
        UUID ownerId,
        UUID subscriberId,
        String subscriberName) {}
