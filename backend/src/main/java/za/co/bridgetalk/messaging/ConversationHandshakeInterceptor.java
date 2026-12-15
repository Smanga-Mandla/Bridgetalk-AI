package za.co.bridgetalk.messaging;

import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import za.co.bridgetalk.conversation.dto.ConversationResponse;
import za.co.bridgetalk.conversation.enums.ConversationStatus;
import za.co.bridgetalk.conversation.service.ConversationNotFoundException;
import za.co.bridgetalk.conversation.service.ConversationService;

import java.util.Map;
import java.util.UUID;

public class ConversationHandshakeInterceptor implements HandshakeInterceptor {

    static final String CONVERSATION_ID_ATTRIBUTE = "conversationId";
    private static final String ENDPOINT_PREFIX = "/ws/conversations/";

    private final ConversationService conversationService;

    public ConversationHandshakeInterceptor(ConversationService conversationService) {
        this.conversationService = conversationService;
    }

    @Override
    public boolean beforeHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Map<String, Object> attributes
    ) {
        String path = request.getURI().getPath();
        if (path == null || !path.startsWith(ENDPOINT_PREFIX)) {
            response.setStatusCode(HttpStatus.BAD_REQUEST);
            return false;
        }

        String idPart = path.substring(ENDPOINT_PREFIX.length());
        if (idPart.isBlank() || idPart.contains("/")) {
            response.setStatusCode(HttpStatus.BAD_REQUEST);
            return false;
        }

        UUID conversationId;
        try {
            conversationId = UUID.fromString(idPart);
        } catch (IllegalArgumentException exception) {
            response.setStatusCode(HttpStatus.BAD_REQUEST);
            return false;
        }

        ConversationResponse conversation;
        try {
            conversation = conversationService.getConversation(conversationId);
        } catch (ConversationNotFoundException exception) {
            response.setStatusCode(HttpStatus.NOT_FOUND);
            return false;
        }
        if (conversation.status() != ConversationStatus.ACTIVE) {
            response.setStatusCode(HttpStatus.CONFLICT);
            return false;
        }

        attributes.put(CONVERSATION_ID_ATTRIBUTE, conversationId);
        return true;
    }

    @Override
    public void afterHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Exception exception
    ) {
    }
}
