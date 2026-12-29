package com.sprint.mopl.dm.application;

import com.sprint.mopl.dm.adapter.persistence.DirectMessageJpaRepository;
import com.sprint.mopl.dm.adapter.web.dto.response.ConversationDto;
import com.sprint.mopl.dm.adapter.web.dto.response.DirectMessageDto;
import com.sprint.mopl.dm.domain.Conversation;
import com.sprint.mopl.dm.domain.DirectMessage;
import com.sprint.mopl.user.adapter.web.dto.response.UserSummary;
import com.sprint.mopl.user.domain.User;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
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

    List<ConversationDto> toDtos(List<Conversation> conversations, UUID currentUserId) {
        if (conversations.isEmpty()) {
            return List.of();
        }

        List<UUID> lastMessageIds =
                conversations.stream()
                        .map(Conversation::getLastMessageId)
                        .filter(Objects::nonNull)
                        .distinct()
                        .toList();

        Map<UUID, DirectMessage> lastMessagesById =
                lastMessageIds.isEmpty()
                        ? Map.of()
                        : directMessageJpaRepository.findAllWithUsersByIdIn(lastMessageIds).stream()
                                .collect(
                                        Collectors.toMap(
                                                DirectMessage::getId, Function.identity()));

        List<UUID> conversationIds = conversations.stream().map(Conversation::getId).toList();
        Set<UUID> unreadConversationIds =
                new HashSet<>(
                        directMessageJpaRepository.findUnreadConversationIds(
                                conversationIds, currentUserId));

        return conversations.stream()
                .map(conversation -> {
                    User partner = conversation.getOtherUser(currentUserId);
                    DirectMessageDto lastestMessage =
                            resolveLastestMessage(conversation, lastMessagesById);
                    boolean hasUnread = unreadConversationIds.contains(conversation.getId());
                    return new ConversationDto(
                            conversation.getId(),
                            toUserSummary(partner),
                            lastestMessage,
                            hasUnread);
                })
                .toList();
    }

    private DirectMessageDto resolveLastestMessage(
            Conversation conversation, Map<UUID, DirectMessage> lastMessagesById) {
        UUID lastMessageId = conversation.getLastMessageId();
        if (lastMessageId == null) {
            return null;
        }
        DirectMessage message = lastMessagesById.get(lastMessageId);
        if (message == null || !message.getConversation().getId().equals(conversation.getId())) {
            return null;
        }
        return toDirectMessageDto(message);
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
