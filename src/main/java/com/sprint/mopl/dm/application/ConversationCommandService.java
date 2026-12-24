package com.sprint.mopl.dm.application;

import com.sprint.mopl.dm.adapter.persistence.ConversationJpaRepository;
import com.sprint.mopl.dm.adapter.web.dto.request.ConversationCreateRequest;
import com.sprint.mopl.dm.adapter.web.dto.response.ConversationDto;
import com.sprint.mopl.dm.application.provided.command.ConversationCommandUseCase;
import com.sprint.mopl.dm.application.required.DmUserReader;
import com.sprint.mopl.dm.domain.Conversation;
import com.sprint.mopl.dm.domain.Conversation.UserIdPair;
import com.sprint.mopl.dm.domain.exception.DmErrorType;
import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.user.domain.User;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
public class ConversationCommandService implements ConversationCommandUseCase {

    private final ConversationJpaRepository conversationJpaRepository;
    private final DmUserReader dmUserReader;
    private final ConversationDtoAssembler conversationDtoAssembler;
    private final TransactionTemplate transactionTemplate;

    @Override
    public ConversationDto create(UUID currentUserId, ConversationCreateRequest request) {
        UUID targetUserId = request.withUserId();
        UserIdPair ordered = Conversation.orderUserIds(currentUserId, targetUserId);

        try {
            return transactionTemplate.execute(
                    status -> findOrCreateTransaction(currentUserId, targetUserId, ordered));
        } catch (DataIntegrityViolationException e) {
            return transactionTemplate.execute(status ->
                    conversationJpaRepository
                            .findByUser1IdAndUser2Id(ordered.user1Id(), ordered.user2Id())
                            .map(conversation ->
                                    conversationDtoAssembler.toDto(conversation, currentUserId))
                            .orElseThrow(() -> e));
        }
    }

    private ConversationDto findOrCreateTransaction(
            UUID currentUserId, UUID targetUserId, UserIdPair ordered) {
        return conversationJpaRepository
                .findByUser1IdAndUser2Id(ordered.user1Id(), ordered.user2Id())
                .map(existing -> conversationDtoAssembler.toDto(existing, currentUserId))
                .orElseGet(() -> createNewConversation(currentUserId, targetUserId));
    }

    private ConversationDto createNewConversation(UUID currentUserId, UUID targetUserId) {
        User currentUser =
                dmUserReader
                        .findById(currentUserId)
                        .orElseThrow(() ->
                                new MoplException(
                                        DmErrorType.TARGET_USER_NOT_FOUND,
                                        Map.of("userId", currentUserId.toString())));

        User targetUser =
                dmUserReader
                        .findById(targetUserId)
                        .orElseThrow(() ->
                                new MoplException(
                                        DmErrorType.TARGET_USER_NOT_FOUND,
                                        Map.of("withUserId", targetUserId.toString())));

        Conversation conversation =
                conversationJpaRepository.saveAndFlush(
                        Conversation.between(currentUser, targetUser));

        return conversationDtoAssembler.toDto(conversation, currentUserId);
    }
}
