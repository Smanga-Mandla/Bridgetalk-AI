package za.co.bridgetalk.conversation.service;

import java.util.UUID;

public class ConversationNotFoundException extends RuntimeException {

    public ConversationNotFoundException(UUID id) {
        super("Conversation not found: " + id);
    }
}
