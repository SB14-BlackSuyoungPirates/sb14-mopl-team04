package com.sprint.mopl.dm.application;

import com.sprint.mopl.dm.adapter.persistence.ConversationJpaRepository;
import com.sprint.mopl.dm.adapter.persistence.DirectMessageJpaRepository;
import com.sprint.mopl.dm.application.provided.command.DirectMessageCommandUseCase;
import com.sprint.mopl.dm.domain.Conversation;
import com.sprint.mopl.dm.domain.DirectMessage;
import com.sprint.mopl.dm.domain.exception.DmErrorType;
import com.sprint.mopl.global.exception.MoplException;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class DirectMessageCommandService implements DirectMessageCommandUseCase {

    private final ConversationJpaRepository conversationJpaRepository;
    private final DirectMessageJpaRepository directMessageJpaRepository;

    @Override
    public void markAsRead(UUID currentUserId, UUID conversationId, UUID directMessageId) {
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

        DirectMessage targetMessage =
                directMessageJpaRepository
                        .findByIdAndConversationId(directMessageId, conversationId)
                        .orElseThrow(() ->
                                new MoplException(
                                        DmErrorType.DIRECT_MESSAGE_NOT_FOUND,
                                        Map.of(
                                                "directMessageId",
                                                String.valueOf(directMessageId))));

        directMessageJpaRepository.markAsReadUpTo(
                conversationId, currentUserId, targetMessage.getCreatedAt(), targetMessage.getId());
    }
}
