package com.sprint.mopl.dm.application;

import com.sprint.mopl.dm.adapter.persistence.ConversationJpaRepository;
import com.sprint.mopl.dm.adapter.web.dto.response.ConversationDto;
import com.sprint.mopl.dm.application.provided.query.ConversationQueryUseCase;
import com.sprint.mopl.dm.domain.Conversation;
import com.sprint.mopl.dm.domain.Conversation.UserIdPair;
import com.sprint.mopl.dm.domain.exception.DmErrorType;
import com.sprint.mopl.global.exception.MoplException;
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
}
