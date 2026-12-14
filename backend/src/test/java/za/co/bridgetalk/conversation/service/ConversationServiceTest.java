package za.co.bridgetalk.conversation.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import za.co.bridgetalk.conversation.dto.ConversationResponse;
import za.co.bridgetalk.conversation.dto.CreateConversationRequest;
import za.co.bridgetalk.conversation.entity.ConversationParticipant;
import za.co.bridgetalk.conversation.entity.ConversationSession;
import za.co.bridgetalk.conversation.enums.ConversationStatus;
import za.co.bridgetalk.conversation.enums.ParticipantRole;
import za.co.bridgetalk.conversation.repository.ConversationParticipantRepository;
import za.co.bridgetalk.conversation.repository.ConversationSessionRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ConversationServiceTest {

    private ConversationSessionRepository sessionRepository;
    private ConversationParticipantRepository participantRepository;
    private ConversationService conversationService;

    @BeforeEach
    void setUp() {
        sessionRepository = mock(ConversationSessionRepository.class);
        participantRepository = mock(ConversationParticipantRepository.class);
        conversationService = new ConversationService(sessionRepository, participantRepository);
    }

    @Test
    void createsWaitingSessionAndTwoParticipantsWithOppositeLanguages() {
        when(sessionRepository.save(any(ConversationSession.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(participantRepository.saveAll(anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ConversationResponse response = conversationService.createConversation(
                new CreateConversationRequest("en", "zu")
        );

        assertEquals(ConversationStatus.WAITING, response.status());
        assertNotNull(response.createdAt());
        assertEquals(2, response.participants().size());
        assertEquals(ParticipantRole.VISITOR, response.participants().get(0).role());
        assertEquals("en", response.participants().get(0).inputLanguage());
        assertEquals("zu", response.participants().get(0).outputLanguage());
        assertEquals(ParticipantRole.CONSULTANT, response.participants().get(1).role());
        assertEquals("zu", response.participants().get(1).inputLanguage());
        assertEquals("en", response.participants().get(1).outputLanguage());
    }

    @Test
    void firstParticipantJoiningLeavesSessionWaiting() {
        UUID id = UUID.randomUUID();
        ConversationSession session = new ConversationSession("en", "zu");
        ConversationParticipant visitor = participant(session, ParticipantRole.VISITOR);
        ConversationParticipant consultant = participant(session, ParticipantRole.CONSULTANT);
        when(sessionRepository.findById(id)).thenReturn(Optional.of(session));
        when(participantRepository.findBySession_IdAndRole(id, ParticipantRole.VISITOR))
                .thenReturn(Optional.of(visitor));
        when(participantRepository.findAllBySession_Id(id)).thenReturn(List.of(visitor, consultant));

        ConversationResponse response = conversationService.joinConversation(id, ParticipantRole.VISITOR);

        assertEquals(ConversationStatus.WAITING, response.status());
        assertTrue(response.participants().get(0).connected());
        assertNotNull(response.participants().get(0).joinedAt());
        assertFalse(response.participants().get(1).connected());
    }

    @Test
    void repeatedJoinKeepsOriginalJoinTime() {
        UUID id = UUID.randomUUID();
        ConversationSession session = new ConversationSession("en", "zu");
        ConversationParticipant visitor = participant(session, ParticipantRole.VISITOR);
        ConversationParticipant consultant = participant(session, ParticipantRole.CONSULTANT);
        when(sessionRepository.findById(id)).thenReturn(Optional.of(session));
        when(participantRepository.findBySession_IdAndRole(id, ParticipantRole.VISITOR))
                .thenReturn(Optional.of(visitor));
        when(participantRepository.findAllBySession_Id(id)).thenReturn(List.of(visitor, consultant));

        conversationService.joinConversation(id, ParticipantRole.VISITOR);
        java.time.Instant originalJoinedAt = visitor.getJoinedAt();
        ConversationResponse response = conversationService.joinConversation(id, ParticipantRole.VISITOR);

        assertEquals(originalJoinedAt, visitor.getJoinedAt());
        assertEquals(originalJoinedAt, response.participants().get(0).joinedAt());
    }

    @Test
    void bothParticipantsJoiningActivatesSession() {
        UUID id = UUID.randomUUID();
        ConversationSession session = new ConversationSession("en", "zu");
        ConversationParticipant visitor = participant(session, ParticipantRole.VISITOR);
        ConversationParticipant consultant = participant(session, ParticipantRole.CONSULTANT);
        visitor.join(java.time.Instant.now());
        when(sessionRepository.findById(id)).thenReturn(Optional.of(session));
        when(participantRepository.findBySession_IdAndRole(id, ParticipantRole.CONSULTANT))
                .thenReturn(Optional.of(consultant));
        when(participantRepository.findAllBySession_Id(id)).thenReturn(List.of(visitor, consultant));

        ConversationResponse response = conversationService.joinConversation(id, ParticipantRole.CONSULTANT);

        assertEquals(ConversationStatus.ACTIVE, response.status());
        assertNotNull(response.startedAt());
        verify(sessionRepository).save(session);
    }

    @Test
    void endingConversationDisconnectsParticipantsAndRecordsEndTime() {
        UUID id = UUID.randomUUID();
        ConversationSession session = new ConversationSession("en", "zu");
        ConversationParticipant visitor = participant(session, ParticipantRole.VISITOR);
        ConversationParticipant consultant = participant(session, ParticipantRole.CONSULTANT);
        visitor.join(java.time.Instant.now());
        consultant.join(java.time.Instant.now());
        session.activate(java.time.Instant.now());
        when(sessionRepository.findById(id)).thenReturn(Optional.of(session));
        when(participantRepository.findAllBySession_Id(id)).thenReturn(List.of(visitor, consultant));

        ConversationResponse response = conversationService.endConversation(id);

        assertEquals(ConversationStatus.ENDED, response.status());
        assertNotNull(response.endedAt());
        assertTrue(response.participants().stream().noneMatch(participant -> participant.connected()));
        verify(participantRepository).saveAll(anyList());
    }

    @Test
    void joiningEndedConversationIsRejected() {
        UUID id = UUID.randomUUID();
        ConversationSession session = new ConversationSession("en", "zu");
        session.end(java.time.Instant.now());
        when(sessionRepository.findById(id)).thenReturn(Optional.of(session));

        assertThrows(
                InvalidConversationOperationException.class,
                () -> conversationService.joinConversation(id, ParticipantRole.VISITOR)
        );
    }

    @Test
    void retrievingMissingConversationIsRejected() {
        UUID id = UUID.randomUUID();
        when(sessionRepository.findById(id)).thenReturn(Optional.empty());

        assertThrows(ConversationNotFoundException.class, () -> conversationService.getConversation(id));
    }

    private ConversationParticipant participant(ConversationSession session, ParticipantRole role) {
        return new ConversationParticipant(
                session,
                role,
                role == ParticipantRole.VISITOR ? "en" : "zu",
                role == ParticipantRole.VISITOR ? "zu" : "en"
        );
    }
}
