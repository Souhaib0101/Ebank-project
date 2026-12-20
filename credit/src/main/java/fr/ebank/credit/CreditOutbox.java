package fr.ebank.credit;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import fr.ebank.common.CreditEvent;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class CreditOutbox {
    private final OutboxRepository outbox;
    private final ObjectMapper json;

    CreditOutbox(OutboxRepository outbox, ObjectMapper json) {
        this.outbox = outbox;
        this.json = json;
    }

    void add(CreditEvent.Kind kind, String clientId, CreditRequest request) {
        CreditEvent event = new CreditEvent(UUID.randomUUID(), kind, request.reference(), clientId,
                request.channel().name(), request.amount(), request.months(), request.status().name(),
                request.reason(), kind == CreditEvent.Kind.SUBMITTED ? request.submittedAt() : request.decidedAt());
        try {
            outbox.save(new OutboxEvent(event.eventId(), event.reference(), json.writeValueAsString(event)));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Cannot serialize credit event", exception);
        }
    }
}
