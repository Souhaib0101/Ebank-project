package fr.ebank.credit;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "credit_outbox")
class OutboxEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long sequence;
    private UUID eventId;
    private UUID reference;
    private String payload;

    protected OutboxEvent() {}

    OutboxEvent(UUID eventId, UUID reference, String payload) {
        this.eventId = eventId;
        this.reference = reference;
        this.payload = payload;
    }

    UUID reference() {
        return reference;
    }

    String payload() {
        return payload;
    }
}
