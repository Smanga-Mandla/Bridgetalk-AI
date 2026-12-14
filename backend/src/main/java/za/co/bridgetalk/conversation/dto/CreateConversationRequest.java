package za.co.bridgetalk.conversation.dto;

import jakarta.validation.constraints.NotBlank;

public record CreateConversationRequest(
        @NotBlank String visitorLanguage,
        @NotBlank String consultantLanguage
) {
}
