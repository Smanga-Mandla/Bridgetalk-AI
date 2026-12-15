package za.co.bridgetalk.messaging.dto;

import za.co.bridgetalk.conversation.enums.ParticipantRole;

import java.time.Instant;
import java.util.UUID;

public record ConversationMessage(
        UUID conversationId,
        ParticipantRole senderRole,
        String message,
        Instant timestamp
) {
}
