package fr.ebank.credit;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface OutboxRepository extends JpaRepository<OutboxEvent, Long> {
    @Query(value = "SELECT * FROM credit_outbox ORDER BY sequence LIMIT 1 FOR UPDATE", nativeQuery = true)
    Optional<OutboxEvent> lockNext();
}
