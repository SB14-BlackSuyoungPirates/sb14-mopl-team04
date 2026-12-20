package com.sprint.mopl.watch.adapter.web.dto.request;

import jakarta.validation.constraints.NotBlank;

public record ContentChatSendRequest(@NotBlank String content) {} // 채팅 내용
