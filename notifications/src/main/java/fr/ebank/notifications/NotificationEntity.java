package fr.ebank.notifications;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "credit_notification")
class NotificationEntity {
    @Id
    private UUID eventId;
    private String clientId;
    private UUID reference;
    private String status;
    private String reason;
    private Instant decidedAt;

    protected NotificationEntity() {}

    NotificationStore.Notification view() {
        return new NotificationStore.Notification(eventId, reference, status, reason, decidedAt);
    }
}
