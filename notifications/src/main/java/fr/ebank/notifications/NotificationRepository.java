package fr.ebank.notifications;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface NotificationRepository extends JpaRepository<NotificationEntity, UUID> {
    @Modifying
    @Query(value = """
            INSERT INTO credit_notification (event_id, client_id, reference, status, reason, decided_at)
            VALUES (:eventId, :clientId, :reference, :status, :reason, :decidedAt)
            ON CONFLICT (event_id) DO NOTHING
            """, nativeQuery = true)
    void insertOnce(UUID eventId, String clientId, UUID reference, String status, String reason, Instant decidedAt);

    List<NotificationEntity> findByClientIdOrderByDecidedAtDescEventIdAsc(String clientId);
}
