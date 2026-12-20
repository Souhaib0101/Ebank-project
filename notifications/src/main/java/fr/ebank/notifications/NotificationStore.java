package fr.ebank.notifications;

import fr.ebank.common.CreditEvent;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class NotificationStore {
    private final NotificationRepository notifications;

    NotificationStore(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    @Transactional
    public void save(CreditEvent event) {
        notifications.insertOnce(event.eventId(), event.clientId(), event.reference(), event.status(),
                event.reason(), event.occurredAt());
    }

    List<Notification> forClient(String clientId) {
        return notifications.findByClientIdOrderByDecidedAtDescEventIdAsc(clientId).stream()
                .map(NotificationEntity::view).toList();
    }

    record Notification(UUID eventId, UUID reference, String status, String reason, Instant decidedAt) {}
}
