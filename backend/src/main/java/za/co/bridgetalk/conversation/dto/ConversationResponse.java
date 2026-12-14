package za.co.bridgetalk.conversation.dto;

import za.co.bridgetalk.conversation.enums.ConversationStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ConversationResponse(
        UUID id,
        String visitorLanguage,
        String consultantLanguage,
        ConversationStatus status,
        Instant createdAt,
        Instant startedAt,
        Instant endedAt,
        List<ParticipantResponse> participants
) {
    public ConversationResponse {
        participants = List.copyOf(participants);
    }
}
