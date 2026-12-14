package za.co.bridgetalk.conversation.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import za.co.bridgetalk.conversation.enums.ConversationStatus;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "conversation_sessions")
public class ConversationSession {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String visitorLanguage;

    @Column(nullable = false)
    private String consultantLanguage;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ConversationStatus status;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant startedAt;

    private Instant endedAt;

    protected ConversationSession() {
    }

    public ConversationSession(String visitorLanguage, String consultantLanguage) {
        this.visitorLanguage = visitorLanguage;
        this.consultantLanguage = consultantLanguage;
        this.status = ConversationStatus.WAITING;
        this.createdAt = Instant.now();
    }

    public void activate(Instant startedAt) {
        if (status == ConversationStatus.WAITING) {
            this.status = ConversationStatus.ACTIVE;
            this.startedAt = startedAt;
        }
    }

    public void end(Instant endedAt) {
        if (status != ConversationStatus.ENDED) {
            this.status = ConversationStatus.ENDED;
            this.endedAt = endedAt;
        }
    }

    public UUID getId() {
        return id;
    }

    public String getVisitorLanguage() {
        return visitorLanguage;
    }

    public String getConsultantLanguage() {
        return consultantLanguage;
    }

    public ConversationStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getEndedAt() {
        return endedAt;
    }
}
