package com.sprint.mopl.dm.application;

import com.sprint.mopl.dm.adapter.persistence.DirectMessageJpaRepository;
import com.sprint.mopl.dm.adapter.web.dto.response.ConversationDto;
import com.sprint.mopl.dm.adapter.web.dto.response.DirectMessageDto;
import com.sprint.mopl.dm.domain.Conversation;
import com.sprint.mopl.dm.domain.DirectMessage;
import com.sprint.mopl.user.adapter.web.dto.response.UserSummary;
import com.sprint.mopl.user.domain.User;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ConversationDtoAssembler {

    private final DirectMessageJpaRepository directMessageJpaRepository;

    ConversationDto toDto(Conversation conversation, UUID currentUserId) {
        User partner = conversation.getOtherUser(currentUserId);

        UUID lastMessageId = conversation.getLastMessageId();
        if (lastMessageId == null) {
            return new ConversationDto(conversation.getId(), toUserSummary(partner), null, false);
        }

        DirectMessageDto lastestMessage =
                directMessageJpaRepository
                        .findWithUsersByIdAndConversationId(lastMessageId, conversation.getId())
                        .map(this::toDirectMessageDto)
                        .orElse(null);

        boolean hasUnread =
                directMessageJpaRepository.existsByConversationIdAndReceiverIdAndReadFalse(
                        conversation.getId(), currentUserId);

        return new ConversationDto(
                conversation.getId(), toUserSummary(partner), lastestMessage, hasUnread);
    }

    private DirectMessageDto toDirectMessageDto(DirectMessage message) {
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
}
