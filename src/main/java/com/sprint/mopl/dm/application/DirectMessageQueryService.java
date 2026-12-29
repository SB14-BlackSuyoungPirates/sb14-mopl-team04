package com.sprint.mopl.dm.application;

import com.sprint.mopl.dm.adapter.persistence.ConversationJpaRepository;
import com.sprint.mopl.dm.adapter.persistence.DirectMessageJpaRepository;
import com.sprint.mopl.dm.adapter.web.dto.request.DirectMessageListRequest;
import com.sprint.mopl.dm.adapter.web.dto.response.DirectMessageDto;
import com.sprint.mopl.dm.application.provided.query.DirectMessageQueryUseCase;
import com.sprint.mopl.dm.domain.Conversation;
import com.sprint.mopl.dm.domain.DirectMessage;
import com.sprint.mopl.dm.domain.exception.DmErrorType;
import com.sprint.mopl.global.dto.CursorResponse;
import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.global.exception.errortype.CommonErrorType;
import com.sprint.mopl.user.adapter.web.dto.response.UserSummary;
import com.sprint.mopl.user.domain.User;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DirectMessageQueryService implements DirectMessageQueryUseCase {

    private final ConversationJpaRepository conversationJpaRepository;
    private final DirectMessageJpaRepository directMessageJpaRepository;

    @Override
    public CursorResponse<DirectMessageDto> getMessages(
            UUID currentUserId, UUID conversationId, DirectMessageListRequest request) {
        validateSortBy(request.sortBy());
        Instant cursorTime = parseCursor(request.cursor(), request.idAfter());

        Conversation conversation =
                conversationJpaRepository
                        .findWithUsersById(conversationId)
                        .orElseThrow(() ->
                                new MoplException(
                                        DmErrorType.CONVERSATION_NOT_FOUND,
                                        Map.of("conversationId", String.valueOf(conversationId))));
        if (!conversation.isParticipant(currentUserId)) {
            throw new MoplException(
                    DmErrorType.CONVERSATION_ACCESS_DENIED,
                    Map.of("conversationId", String.valueOf(conversationId)));
        }

        List<DirectMessage> fetched =
                directMessageJpaRepository.findPageByConversation(
                        conversationId,
                        cursorTime,
                        request.idAfter(),
                        request.limit(),
                        request.sortDirection());
        long totalCount = directMessageJpaRepository.countByConversationId(conversationId);

        boolean hasNext = fetched.size() > request.limit();
        List<DirectMessage> page = hasNext ? fetched.subList(0, request.limit()) : fetched;

        String nextCursor = null;
        UUID nextIdAfter = null;
        if (hasNext && !page.isEmpty()) {
            DirectMessage last = page.getLast();
            nextCursor = last.getCreatedAt().toString();
            nextIdAfter = last.getId();
        }

        List<DirectMessageDto> data = page.stream().map(this::toDto).toList();
        return new CursorResponse<>(
                data,
                nextCursor,
                nextIdAfter,
                hasNext,
                totalCount,
                request.sortBy(),
                request.sortDirection());
    }

    private DirectMessageDto toDto(DirectMessage message) {
        return new DirectMessageDto(
                message.getId(),
                message.getConversation().getId(),
                message.getCreatedAt(),
                toUserSummary(message.getSender()),
                toUserSummary(message.getReceiver()),
                message.getContent());
    }

    private UserSummary toUserSummary(User user) {
        return new UserSummary(user.getId(), user.getName(), user.getProfileImageUrl());
    }

    private void validateSortBy(String sortBy) {
        if (!DirectMessageListRequest.DEFAULT_SORT_BY.equals(sortBy)) {
            throw new MoplException(
                    CommonErrorType.INVALID_REQUEST,
                    Map.of("sortBy", "지원하지 않는 정렬 기준입니다: " + sortBy));
        }
    }

    private Instant parseCursor(String cursor, UUID idAfter) {
        if (cursor == null) {
            if (idAfter != null) {
                throw new MoplException(
                        CommonErrorType.INVALID_CURSOR,
                        Map.of("idAfter", "cursor 없이 idAfter만 사용할 수 없습니다"));
            }
            return null;
        }
        try {
            return Instant.parse(cursor);
        } catch (DateTimeParseException e) {
            throw new MoplException(
                    CommonErrorType.INVALID_CURSOR, Map.of("cursor", "유효하지 않은 날짜 커서 형식입니다"), e);
        }
    }
}
