package za.co.bridgetalk.conversation.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import za.co.bridgetalk.conversation.entity.ConversationParticipant;
import za.co.bridgetalk.conversation.enums.ParticipantRole;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConversationParticipantRepository extends JpaRepository<ConversationParticipant, UUID> {

    List<ConversationParticipant> findAllBySession_Id(UUID sessionId);

    Optional<ConversationParticipant> findBySession_IdAndRole(UUID sessionId, ParticipantRole role);
}
