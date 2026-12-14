package za.co.bridgetalk.conversation.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import za.co.bridgetalk.conversation.dto.ConversationResponse;
import za.co.bridgetalk.conversation.dto.CreateConversationRequest;
import za.co.bridgetalk.conversation.enums.ParticipantRole;
import za.co.bridgetalk.conversation.service.ConversationService;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/conversations")
public class ConversationController {

    private final ConversationService conversationService;

    public ConversationController(ConversationService conversationService) {
        this.conversationService = conversationService;
    }

    @PostMapping
    public ResponseEntity<ConversationResponse> createConversation(
            @Valid @RequestBody CreateConversationRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(conversationService.createConversation(request));
    }

    @PostMapping("/{id}/participants/{role}/join")
    public ConversationResponse joinConversation(
            @PathVariable UUID id,
            @PathVariable ParticipantRole role
    ) {
        return conversationService.joinConversation(id, role);
    }

    @GetMapping("/{id}")
    public ConversationResponse getConversation(@PathVariable UUID id) {
        return conversationService.getConversation(id);
    }

    @PostMapping("/{id}/end")
    public ConversationResponse endConversation(@PathVariable UUID id) {
        return conversationService.endConversation(id);
    }
}
