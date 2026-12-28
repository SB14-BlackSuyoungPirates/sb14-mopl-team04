package com.sprint.mopl.follow.application.event;

import java.util.UUID;

public record UserFollowedEvent(UUID followerId, String followerName, UUID followeeId) {}
