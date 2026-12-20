package com.sprint.mopl.dm.adapter.web.dto.response;

import com.sprint.mopl.user.adapter.web.dto.response.UserSummary;
import java.util.UUID;

public record ConversationDto(
        UUID id, // 대화 ID
        UserSummary with, // 대화 상대 정보
        DirectMessageDto lastestMessage, // 마지막 메시지 내용 (코드잇 제공 프론트엔드 오타에 맞춤 — 변경 금지)
        boolean hasUnread) {} // 읽지 않은 메시지 존재 여부
