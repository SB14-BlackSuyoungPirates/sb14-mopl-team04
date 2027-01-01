package com.sprint.mopl.playlist.adapter.web.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PlaylistCreateRequest(
        @NotBlank @Size(max = 100) String title, @NotBlank @Size(max = 500) String description) {}
