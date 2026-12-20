package fr.ebank.common;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CreditEvent(
        UUID eventId, Kind kind, UUID reference, String clientId, String channel,
        BigDecimal amount, int months, String status, String reason, Instant occurredAt
) {
    public static final String TOPIC = "credit.events.v1";

    public enum Kind {
        SUBMITTED, DECIDED
    }
}
