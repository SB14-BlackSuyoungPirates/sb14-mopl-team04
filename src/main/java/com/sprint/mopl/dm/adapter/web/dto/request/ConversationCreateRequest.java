package com.sprint.mopl.dm.adapter.web.dto.request;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record ConversationCreateRequest(@NotNull UUID withUserId) {} // 대화 상대 정보 ID
