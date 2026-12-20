package com.sprint.mopl.dm.adapter.web.dto.response;

import com.sprint.mopl.user.adapter.web.dto.response.UserSummary;
import java.time.Instant;
import java.util.UUID;

public record DirectMessageDto(
        UUID id, // 메시지 ID
        UUID conversationId, // 대화 ID
        Instant createdAt, // 메시지 생성 시간
        UserSummary sender, // 발신자 정보
        UserSummary receiver, // 수신자 정보
        String content) {} // 메시지 내용
