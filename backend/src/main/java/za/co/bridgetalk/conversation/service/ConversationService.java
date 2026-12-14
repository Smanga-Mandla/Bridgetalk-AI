package za.co.bridgetalk.conversation.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import za.co.bridgetalk.conversation.dto.ConversationResponse;
import za.co.bridgetalk.conversation.dto.CreateConversationRequest;
import za.co.bridgetalk.conversation.dto.ParticipantResponse;
import za.co.bridgetalk.conversation.entity.ConversationParticipant;
import za.co.bridgetalk.conversation.entity.ConversationSession;
import za.co.bridgetalk.conversation.enums.ConversationStatus;
import za.co.bridgetalk.conversation.enums.ParticipantRole;
import za.co.bridgetalk.conversation.repository.ConversationParticipantRepository;
import za.co.bridgetalk.conversation.repository.ConversationSessionRepository;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class ConversationService {

    private final ConversationSessionRepository sessionRepository;
    private final ConversationParticipantRepository participantRepository;

    public ConversationService(
            ConversationSessionRepository sessionRepository,
            ConversationParticipantRepository participantRepository
    ) {
        this.sessionRepository = sessionRepository;
        this.participantRepository = participantRepository;
    }

    @Transactional
    public ConversationResponse createConversation(CreateConversationRequest request) {
        ConversationSession session = sessionRepository.save(
                new ConversationSession(request.visitorLanguage(), request.consultantLanguage())
        );
        List<ConversationParticipant> participants = participantRepository.saveAll(List.of(
                new ConversationParticipant(
                        session,
                        ParticipantRole.VISITOR,
                        request.visitorLanguage(),
                        request.consultantLanguage()
                ),
                new ConversationParticipant(
                        session,
                        ParticipantRole.CONSULTANT,
                        request.consultantLanguage(),
                        request.visitorLanguage()
                )
        ));
        return toResponse(session, participants);
    }

    @Transactional
    public ConversationResponse joinConversation(UUID id, ParticipantRole role) {
        ConversationSession session = findSession(id);
        if (session.getStatus() == ConversationStatus.ENDED) {
            throw new InvalidConversationOperationException("Cannot join an ended conversation");
        }

        ConversationParticipant participant = participantRepository
                .findBySession_IdAndRole(id, role)
                .orElseThrow(() -> new InvalidConversationOperationException(
                        "Participant role does not exist in this conversation"
                ));
        participant.join(Instant.now());
        participantRepository.save(participant);

        List<ConversationParticipant> participants = participantRepository.findAllBySession_Id(id);
        if (session.getStatus() == ConversationStatus.WAITING
                && participants.size() == 2
                && participants.stream().allMatch(ConversationParticipant::isConnected)) {
            session.activate(Instant.now());
            sessionRepository.save(session);
        }
        return toResponse(session, participants);
    }

    @Transactional(readOnly = true)
    public ConversationResponse getConversation(UUID id) {
        ConversationSession session = findSession(id);
        List<ConversationParticipant> participants = participantRepository.findAllBySession_Id(id);
        return toResponse(session, participants);
    }

    @Transactional
    public ConversationResponse endConversation(UUID id) {
        ConversationSession session = findSession(id);
        session.end(Instant.now());
        List<ConversationParticipant> participants = participantRepository.findAllBySession_Id(id);
        participants.forEach(ConversationParticipant::disconnect);
        participantRepository.saveAll(participants);
        sessionRepository.save(session);
        return toResponse(session, participants);
    }

    private ConversationSession findSession(UUID id) {
        return sessionRepository.findById(id).orElseThrow(() -> new ConversationNotFoundException(id));
    }

    private ConversationResponse toResponse(
            ConversationSession session,
            List<ConversationParticipant> participants
    ) {
        List<ParticipantResponse> participantResponses = participants.stream()
                .sorted(Comparator.comparing(ConversationParticipant::getRole))
                .map(participant -> new ParticipantResponse(
                        participant.getId(),
                        participant.getRole(),
                        participant.getInputLanguage(),
                        participant.getOutputLanguage(),
                        participant.isConnected(),
                        participant.getJoinedAt()
                ))
                .toList();

        return new ConversationResponse(
                session.getId(),
                session.getVisitorLanguage(),
                session.getConsultantLanguage(),
                session.getStatus(),
                session.getCreatedAt(),
                session.getStartedAt(),
                session.getEndedAt(),
                participantResponses
        );
    }
}
