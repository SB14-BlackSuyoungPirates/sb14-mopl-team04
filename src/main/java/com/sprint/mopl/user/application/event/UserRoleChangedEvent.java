package com.sprint.mopl.user.application.event;

import com.sprint.mopl.global.type.Role;
import java.util.UUID;

public record UserRoleChangedEvent(UUID eventId, UUID userId, Role previousRole, Role newRole) {

    public static UserRoleChangedEvent of(UUID userId, Role previousRole, Role newRole) {
        return new UserRoleChangedEvent(UUID.randomUUID(), userId, previousRole, newRole);
    }
}
