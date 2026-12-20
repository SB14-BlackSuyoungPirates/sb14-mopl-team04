package com.sprint.mopl.playlist.adapter.web.dto.request;

public record PlaylistUpdateRequest(
        String title, // 플레이리스트 제목
        String description) {} // 플레이리스트 설명
