package com.sprint.mopl.watch.adapter.web.dto.response;

import com.sprint.mopl.user.adapter.web.dto.response.UserSummary;

public record ContentChatDto(
        UserSummary sender, // 발신자 정보
        String content) {} // 채팅 내용
