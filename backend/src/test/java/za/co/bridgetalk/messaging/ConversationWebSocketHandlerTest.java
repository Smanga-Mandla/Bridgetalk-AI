package za.co.bridgetalk.messaging;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.ObjectMapper;
import za.co.bridgetalk.conversation.dto.ConversationResponse;
import za.co.bridgetalk.conversation.enums.ConversationStatus;
import za.co.bridgetalk.conversation.enums.ParticipantRole;
import za.co.bridgetalk.conversation.service.ConversationService;
import za.co.bridgetalk.messaging.dto.ConversationMessage;
import za.co.bridgetalk.messaging.dto.IncomingConversationMessage;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ConversationWebSocketHandlerTest {

    private static final UUID CONVERSATION_ID = UUID.randomUUID();

    private final ObjectMapper objectMapper = new ObjectMapper();
    private ConversationService conversationService;
    private ConversationWebSocketHandler handler;

    @BeforeEach
    void setUp() {
        conversationService = mock(ConversationService.class);
        when(conversationService.getConversation(CONVERSATION_ID))
                .thenReturn(conversation(ConversationStatus.ACTIVE));
        handler = new ConversationWebSocketHandler(conversationService, objectMapper);
    }

    @Test
    void deliversVisitorMessageToConsultantWithoutEchoingToVisitor() throws Exception {
        WebSocketSession visitor = session("visitor");
        WebSocketSession consultant = session("consultant");
        handler.afterConnectionEstablished(visitor);
        handler.afterConnectionEstablished(consultant);

        handler.handleMessage(visitor, incoming(ParticipantRole.VISITOR, "Hello"));

        ConversationMessage delivered = receivedMessage(consultant);
        assertEquals(CONVERSATION_ID, delivered.conversationId());
        assertEquals(ParticipantRole.VISITOR, delivered.senderRole());
        assertEquals("Hello", delivered.message());
        assertNotNull(delivered.timestamp());
        verify(visitor, never()).sendMessage(any());
    }

    @Test
    void deliversConsultantMessageToVisitorWithoutEchoingToConsultant() throws Exception {
        WebSocketSession visitor = session("visitor");
        WebSocketSession consultant = session("consultant");
        handler.afterConnectionEstablished(visitor);
        handler.afterConnectionEstablished(consultant);

        handler.handleMessage(consultant, incoming(ParticipantRole.CONSULTANT, "Welcome"));

        ConversationMessage delivered = receivedMessage(visitor);
        assertEquals(ParticipantRole.CONSULTANT, delivered.senderRole());
        assertEquals("Welcome", delivered.message());
        verify(consultant, never()).sendMessage(any());
    }

    @Test
    void rejectsEmptyMessage() throws Exception {
        WebSocketSession visitor = session("visitor");
        handler.afterConnectionEstablished(visitor);

        handler.handleMessage(visitor, incoming(ParticipantRole.VISITOR, "  "));

        verify(visitor).close(CloseStatus.POLICY_VIOLATION);
    }

    @Test
    void rejectsUnsupportedSenderRole() throws Exception {
        WebSocketSession visitor = session("visitor");
        handler.afterConnectionEstablished(visitor);

        handler.handleMessage(
                visitor,
                new TextMessage("{\"conversationId\":\"" + CONVERSATION_ID
                        + "\",\"senderRole\":\"ADMIN\",\"message\":\"Hello\"}")
        );

        verify(visitor).close(CloseStatus.BAD_DATA);
    }

    @Test
    void disconnectReleasesParticipantSlotForReconnect() throws Exception {
        WebSocketSession visitor = session("visitor");
        WebSocketSession consultant = session("consultant");
        handler.afterConnectionEstablished(visitor);
        handler.afterConnectionEstablished(consultant);

        handler.handleMessage(visitor, incoming(ParticipantRole.VISITOR, "First"));
        handler.afterConnectionClosed(consultant, CloseStatus.NORMAL);
        clearInvocations(consultant);

        WebSocketSession reconnectedConsultant = session("consultant-reconnected");
        handler.afterConnectionEstablished(reconnectedConsultant);
        handler.handleMessage(visitor, incoming(ParticipantRole.VISITOR, "Second"));

        assertEquals("Second", receivedMessage(reconnectedConsultant).message());
        verify(consultant, never()).sendMessage(any());
    }

    @Test
    void rejectsThirdConnectionToConversation() throws Exception {
        WebSocketSession visitor = session("visitor");
        WebSocketSession consultant = session("consultant");
        WebSocketSession third = session("third");
        handler.afterConnectionEstablished(visitor);
        handler.afterConnectionEstablished(consultant);

        handler.afterConnectionEstablished(third);

        verify(third).close(CloseStatus.POLICY_VIOLATION);
    }

    private WebSocketSession session(String sessionId) {
        WebSocketSession session = mock(WebSocketSession.class);
        Map<String, Object> attributes = new HashMap<>();
        attributes.put(ConversationHandshakeInterceptor.CONVERSATION_ID_ATTRIBUTE, CONVERSATION_ID);
        when(session.getAttributes()).thenReturn(attributes);
        when(session.getId()).thenReturn(sessionId);
        when(session.isOpen()).thenReturn(true);
        return session;
    }

    private TextMessage incoming(ParticipantRole role, String message) throws Exception {
        return new TextMessage(objectMapper.writeValueAsString(
                new IncomingConversationMessage(CONVERSATION_ID, role, message)
        ));
    }

    private ConversationMessage receivedMessage(WebSocketSession session) throws Exception {
        org.mockito.ArgumentCaptor<WebSocketMessage> messageCaptor =
                org.mockito.ArgumentCaptor.forClass(WebSocketMessage.class);
        verify(session).sendMessage(messageCaptor.capture());
        TextMessage textMessage = (TextMessage) messageCaptor.getValue();
        return objectMapper.readValue(textMessage.getPayload(), ConversationMessage.class);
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
