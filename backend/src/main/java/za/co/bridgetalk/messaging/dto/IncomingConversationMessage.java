package za.co.bridgetalk.messaging.dto;

import za.co.bridgetalk.conversation.enums.ParticipantRole;

import java.util.UUID;

public record IncomingConversationMessage(
        UUID conversationId,
        ParticipantRole senderRole,
        String message
) {
}
