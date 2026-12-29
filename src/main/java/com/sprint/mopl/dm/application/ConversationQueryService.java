package com.sprint.mopl.dm.application;

import com.sprint.mopl.dm.adapter.persistence.ConversationJpaRepository;
import com.sprint.mopl.dm.adapter.web.dto.request.ConversationListRequest;
import com.sprint.mopl.dm.adapter.web.dto.response.ConversationDto;
import com.sprint.mopl.dm.application.provided.query.ConversationQueryUseCase;
import com.sprint.mopl.dm.domain.Conversation;
import com.sprint.mopl.dm.domain.Conversation.UserIdPair;
import com.sprint.mopl.dm.domain.exception.DmErrorType;
import com.sprint.mopl.global.dto.CursorResponse;
import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.global.exception.errortype.CommonErrorType;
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
public class ConversationQueryService implements ConversationQueryUseCase {

    private final ConversationJpaRepository conversationJpaRepository;
    private final ConversationDtoAssembler conversationDtoAssembler;

    @Override
    public ConversationDto getById(UUID currentUserId, UUID conversationId) {
        Conversation conversation =
                conversationJpaRepository
                        .findWithUsersById(conversationId)
                        .orElseThrow(() ->
                                new MoplException(
                                        DmErrorType.CONVERSATION_NOT_FOUND,
                                        Map.of("conversationId", String.valueOf(conversationId))));

        return conversationDtoAssembler.toDto(conversation, currentUserId);
    }

    @Override
    public ConversationDto getWithUser(UUID currentUserId, UUID targetUserId) {
        UserIdPair ordered = Conversation.orderUserIds(currentUserId, targetUserId);

        Conversation conversation =
                conversationJpaRepository
                        .findByUser1IdAndUser2Id(ordered.user1Id(), ordered.user2Id())
                        .orElseThrow(() ->
                                new MoplException(
                                        DmErrorType.CONVERSATION_NOT_FOUND,
                                        Map.of("userId", String.valueOf(targetUserId))));

        return conversationDtoAssembler.toDto(conversation, currentUserId);
    }

    @Override
    public CursorResponse<ConversationDto> getConversations(
            UUID currentUserId, ConversationListRequest request) {
        validateSortBy(request.sortBy());
        Instant cursorTime = parseCursor(request.cursor(), request.idAfter());

        List<Conversation> fetched =
                conversationJpaRepository.findPageByUser(
                        currentUserId,
                        request.keywordLike(),
                        cursorTime,
                        request.idAfter(),
                        request.limit(),
                        request.sortDirection());
        long totalCount =
                conversationJpaRepository.countByUser(currentUserId, request.keywordLike());

        boolean hasNext = fetched.size() > request.limit();
        List<Conversation> page = hasNext ? fetched.subList(0, request.limit()) : fetched;

        String nextCursor = null;
        UUID nextIdAfter = null;
        if (hasNext && !page.isEmpty()) {
            Conversation last = page.getLast();
            nextCursor = last.getCreatedAt().toString();
            nextIdAfter = last.getId();
        }

        List<ConversationDto> data = conversationDtoAssembler.toDtos(page, currentUserId);
        return new CursorResponse<>(
                data,
                nextCursor,
                nextIdAfter,
                hasNext,
                totalCount,
                request.sortBy(),
                request.sortDirection());
    }

    private void validateSortBy(String sortBy) {
        if (!ConversationListRequest.DEFAULT_SORT_BY.equals(sortBy)) {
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
