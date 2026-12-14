package za.co.bridgetalk.conversation.dto;

import za.co.bridgetalk.conversation.enums.ParticipantRole;

import java.time.Instant;
import java.util.UUID;

public record ParticipantResponse(
        UUID id,
        ParticipantRole role,
        String inputLanguage,
        String outputLanguage,
        boolean connected,
        Instant joinedAt
) {
}
