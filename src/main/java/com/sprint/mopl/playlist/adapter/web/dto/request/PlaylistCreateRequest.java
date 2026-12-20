package com.sprint.mopl.playlist.adapter.web.dto.request;

import jakarta.validation.constraints.NotBlank;

public record PlaylistCreateRequest(
        @NotBlank String title, // 플레이리스트 제목
        @NotBlank String description) {} // 플레이리스트 설명
