package za.co.bridgetalk.conversation.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import za.co.bridgetalk.conversation.enums.ParticipantRole;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "conversation_participants",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_conversation_participant_role",
                columnNames = {"session_id", "participant_role"}
        )
)
public class ConversationParticipant {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private ConversationSession session;

    @Enumerated(EnumType.STRING)
    @Column(name = "participant_role", nullable = false)
    private ParticipantRole role;

    @Column(nullable = false)
    private String inputLanguage;

    @Column(nullable = false)
    private String outputLanguage;

    @Column(nullable = false)
    private boolean connected;

    private Instant joinedAt;

    protected ConversationParticipant() {
    }

    public ConversationParticipant(
            ConversationSession session,
            ParticipantRole role,
            String inputLanguage,
            String outputLanguage
    ) {
        this.session = session;
        this.role = role;
        this.inputLanguage = inputLanguage;
        this.outputLanguage = outputLanguage;
        this.connected = false;
    }

    public void join(Instant joinedAt) {
        if (!connected) {
            this.connected = true;
            this.joinedAt = joinedAt;
        }
    }

    public void disconnect() {
        this.connected = false;
    }

    public UUID getId() {
        return id;
    }

    public ConversationSession getSession() {
        return session;
    }

    public ParticipantRole getRole() {
        return role;
    }

    public String getInputLanguage() {
        return inputLanguage;
    }

    public String getOutputLanguage() {
        return outputLanguage;
    }

    public boolean isConnected() {
        return connected;
    }

    public Instant getJoinedAt() {
        return joinedAt;
    }
}
