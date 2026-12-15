package za.co.bridgetalk.messaging;

import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import za.co.bridgetalk.conversation.dto.ConversationResponse;
import za.co.bridgetalk.conversation.enums.ConversationStatus;
import za.co.bridgetalk.conversation.enums.ParticipantRole;
import za.co.bridgetalk.conversation.service.ConversationNotFoundException;
import za.co.bridgetalk.conversation.service.ConversationService;
import za.co.bridgetalk.messaging.dto.ConversationMessage;
import za.co.bridgetalk.messaging.dto.IncomingConversationMessage;

import java.io.IOException;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicBoolean;

public class ConversationWebSocketHandler extends TextWebSocketHandler {

    private static final int SEND_TIME_LIMIT_MILLIS = 10_000;
    private static final int SEND_BUFFER_SIZE_LIMIT_BYTES = 512 * 1024;
    private static final CloseStatus INVALID_MESSAGE = CloseStatus.POLICY_VIOLATION;

    private final ConversationService conversationService;
    private final ObjectMapper objectMapper;
    private final ConcurrentMap<UUID, ConversationConnections> connectionsByConversation =
            new ConcurrentHashMap<>();

    public ConversationWebSocketHandler(
            ConversationService conversationService,
            ObjectMapper objectMapper
    ) {
        this.conversationService = conversationService;
        this.objectMapper = objectMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws IOException {
        UUID conversationId = conversationId(session);
        if (conversationId == null) {
            closeSession(session, INVALID_MESSAGE);
            return;
        }

        WebSocketSession safeSession = new ConcurrentWebSocketSessionDecorator(
                session,
                SEND_TIME_LIMIT_MILLIS,
                SEND_BUFFER_SIZE_LIMIT_BYTES
        );
        AtomicBoolean accepted = new AtomicBoolean();
        connectionsByConversation.compute(conversationId, (id, connections) -> {
            ConversationConnections current = connections == null
                    ? new ConversationConnections()
                    : connections;
            accepted.set(current.add(safeSession));
            return current;
        });

        if (!accepted.get()) {
            closeSession(session, INVALID_MESSAGE);
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage textMessage) throws Exception {
        UUID conversationId = conversationId(session);
        if (conversationId == null || !isActiveConversation(conversationId)) {
            closeConversation(conversationId, INVALID_MESSAGE);
            closeSession(session, INVALID_MESSAGE);
            return;
        }

        IncomingConversationMessage incoming;
        try {
            incoming = objectMapper.readValue(textMessage.getPayload(), IncomingConversationMessage.class);
        } catch (JacksonException exception) {
            closeSession(session, CloseStatus.BAD_DATA);
            return;
        }
        if (incoming.conversationId() == null
                || !conversationId.equals(incoming.conversationId())
                || incoming.senderRole() == null
                || incoming.message() == null
                || incoming.message().isBlank()) {
            closeSession(session, INVALID_MESSAGE);
            return;
        }

        ConversationConnections connections = connectionsByConversation.get(conversationId);
        if (connections == null) {
            closeSession(session, INVALID_MESSAGE);
            return;
        }
        Binding binding = connections.bindAndFindPeer(session.getId(), incoming.senderRole());
        if (!binding.valid()) {
            closeSession(session, INVALID_MESSAGE);
            return;
        }
        if (binding.peer() == null || !binding.peer().isOpen()) {
            return;
        }

        ConversationMessage outgoing = new ConversationMessage(
                conversationId,
                incoming.senderRole(),
                incoming.message(),
                Instant.now()
        );
        String serialized = objectMapper.writeValueAsString(outgoing);
        try {
            binding.peer().sendMessage(new TextMessage(serialized));
        } catch (IOException exception) {
            closeSession(binding.peer(), CloseStatus.SERVER_ERROR);
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        UUID conversationId = conversationId(session);
        if (conversationId == null) {
            return;
        }
        connectionsByConversation.computeIfPresent(conversationId, (id, connections) -> {
            connections.remove(session.getId());
            return connections.isEmpty() ? null : connections;
        });
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        closeSession(session, CloseStatus.SERVER_ERROR);
    }

    private boolean isActiveConversation(UUID conversationId) {
        try {
            ConversationResponse conversation = conversationService.getConversation(conversationId);
            return conversation.status() == ConversationStatus.ACTIVE;
        } catch (ConversationNotFoundException exception) {
            return false;
        }
    }

    private void closeConversation(UUID conversationId, CloseStatus status) {
        if (conversationId == null) {
            return;
        }
        ConversationConnections connections = connectionsByConversation.get(conversationId);
        if (connections != null) {
            connections.closeAll(status);
        }
    }

    private UUID conversationId(WebSocketSession session) {
        Object value = session.getAttributes().get(ConversationHandshakeInterceptor.CONVERSATION_ID_ATTRIBUTE);
        return value instanceof UUID id ? id : null;
    }

    private void closeSession(WebSocketSession session, CloseStatus status) {
        if (session.isOpen()) {
            try {
                session.close(status);
            } catch (IOException exception) {
                // The connection is already unusable; no payload or credentials are logged.
            }
        }
    }

    private record Binding(boolean valid, WebSocketSession peer) {
    }

    private static final class ConversationConnections {

        private final ConcurrentMap<String, WebSocketSession> sessions = new ConcurrentHashMap<>();
        private final ConcurrentMap<String, ParticipantRole> rolesBySession = new ConcurrentHashMap<>();
        private final ConcurrentMap<ParticipantRole, WebSocketSession> sessionsByRole =
                new ConcurrentHashMap<>();

        synchronized boolean add(WebSocketSession session) {
            if (sessions.size() >= 2) {
                return false;
            }
            return sessions.putIfAbsent(session.getId(), session) == null;
        }

        synchronized Binding bindAndFindPeer(String sessionId, ParticipantRole role) {
            if (!sessions.containsKey(sessionId)) {
                return new Binding(false, null);
            }

            ParticipantRole existingRole = rolesBySession.get(sessionId);
            WebSocketSession existingOwner = sessionsByRole.get(role);
            if ((existingRole != null && existingRole != role)
                    || (existingOwner != null && !existingOwner.getId().equals(sessionId))) {
                return new Binding(false, null);
            }

            rolesBySession.put(sessionId, role);
            WebSocketSession sender = sessions.get(sessionId);
            sessionsByRole.put(role, sender);
            ParticipantRole peerRole = role == ParticipantRole.VISITOR
                    ? ParticipantRole.CONSULTANT
                    : ParticipantRole.VISITOR;
            WebSocketSession peer = sessionsByRole.get(peerRole);
            if (peer == null) {
                for (WebSocketSession candidate : sessions.values()) {
                    if (!candidate.getId().equals(sessionId)) {
                        ParticipantRole candidateRole = rolesBySession.get(candidate.getId());
                        if (candidateRole != null && candidateRole != peerRole) {
                            return new Binding(false, null);
                        }
                        rolesBySession.put(candidate.getId(), peerRole);
                        sessionsByRole.put(peerRole, candidate);
                        peer = candidate;
                        break;
                    }
                }
            }
            return new Binding(true, peer);
        }

        synchronized void remove(String sessionId) {
            sessions.remove(sessionId);
            ParticipantRole role = rolesBySession.remove(sessionId);
            if (role != null) {
                sessionsByRole.remove(role);
            }
        }

        synchronized boolean isEmpty() {
            return sessions.isEmpty();
        }

        synchronized void closeAll(CloseStatus status) {
            for (WebSocketSession session : sessions.values()) {
                if (session.isOpen()) {
                    try {
                        session.close(status);
                    } catch (IOException exception) {
                        // Connection cleanup is completed by afterConnectionClosed.
                    }
                }
            }
        }
    }
}
