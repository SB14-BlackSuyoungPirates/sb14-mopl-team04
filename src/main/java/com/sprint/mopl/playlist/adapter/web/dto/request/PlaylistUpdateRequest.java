package com.sprint.mopl.playlist.adapter.web.dto.request;

import jakarta.validation.constraints.Size;

public record PlaylistUpdateRequest(
        @Size(max = 100) String title, @Size(max = 500) String description) {}
