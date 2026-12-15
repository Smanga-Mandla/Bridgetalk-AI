package za.co.bridgetalk.messaging;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.socket.WebSocketHandler;
import za.co.bridgetalk.conversation.dto.ConversationResponse;
import za.co.bridgetalk.conversation.enums.ConversationStatus;
import za.co.bridgetalk.conversation.service.ConversationNotFoundException;
import za.co.bridgetalk.conversation.service.ConversationService;

import java.net.URI;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ConversationHandshakeInterceptorTest {

    private static final UUID CONVERSATION_ID = UUID.randomUUID();

    private ConversationService conversationService;
    private ConversationHandshakeInterceptor interceptor;
    private ServerHttpRequest request;
    private ServerHttpResponse response;
    private WebSocketHandler webSocketHandler;

    @BeforeEach
    void setUp() {
        conversationService = mock(ConversationService.class);
        interceptor = new ConversationHandshakeInterceptor(conversationService);
        request = mock(ServerHttpRequest.class);
        response = mock(ServerHttpResponse.class);
        webSocketHandler = mock(WebSocketHandler.class);
        when(request.getURI()).thenReturn(
                URI.create("ws://localhost/ws/conversations/" + CONVERSATION_ID)
        );
    }

    @Test
    void acceptsConnectionToActiveConversation() throws Exception {
        when(conversationService.getConversation(CONVERSATION_ID))
                .thenReturn(conversation(ConversationStatus.ACTIVE));
        Map<String, Object> attributes = new HashMap<>();

        boolean accepted = interceptor.beforeHandshake(request, response, webSocketHandler, attributes);

        assertTrue(accepted);
        assertEquals(CONVERSATION_ID, attributes.get(ConversationHandshakeInterceptor.CONVERSATION_ID_ATTRIBUTE));
    }

    @Test
    void rejectsNonexistentConversation() throws Exception {
        when(conversationService.getConversation(CONVERSATION_ID))
                .thenThrow(new ConversationNotFoundException(CONVERSATION_ID));

        boolean accepted = interceptor.beforeHandshake(request, response, webSocketHandler, new HashMap<>());

        assertFalse(accepted);
        verify(response).setStatusCode(HttpStatus.NOT_FOUND);
    }

    @Test
    void rejectsConversationThatIsNotActive() throws Exception {
        when(conversationService.getConversation(CONVERSATION_ID))
                .thenReturn(conversation(ConversationStatus.ENDED));

        boolean accepted = interceptor.beforeHandshake(request, response, webSocketHandler, new HashMap<>());

        assertFalse(accepted);
        verify(response).setStatusCode(HttpStatus.CONFLICT);
    }

    private ConversationResponse conversation(ConversationStatus status) {
        return new ConversationResponse(
                CONVERSATION_ID,
                "en",
                "zu",
                status,
                Instant.now(),
                null,
                null,
                List.of()
        );
    }
}
