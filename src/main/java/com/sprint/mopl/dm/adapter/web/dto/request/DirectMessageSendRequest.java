package com.sprint.mopl.dm.adapter.web.dto.request;

import jakarta.validation.constraints.NotBlank;

public record DirectMessageSendRequest(@NotBlank String content) {} // 메시지 내용
