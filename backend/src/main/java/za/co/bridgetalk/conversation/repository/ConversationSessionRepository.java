package za.co.bridgetalk.conversation.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import za.co.bridgetalk.conversation.entity.ConversationSession;

import java.util.UUID;

public interface ConversationSessionRepository extends JpaRepository<ConversationSession, UUID> {
}
