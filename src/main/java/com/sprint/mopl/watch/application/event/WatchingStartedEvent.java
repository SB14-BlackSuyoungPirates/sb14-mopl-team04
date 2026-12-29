package com.sprint.mopl.watch.application.event;

import java.time.Instant;
import java.util.UUID;

public record WatchingStartedEvent(
        UUID watcherId,
        String watcherName,
        UUID contentId,
        String contentTitle,
        Instant startedAt) {}
