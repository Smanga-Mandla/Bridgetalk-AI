package za.co.bridgetalk.conversation.service;

public class InvalidConversationOperationException extends RuntimeException {

    public InvalidConversationOperationException(String message) {
        super(message);
    }
}
