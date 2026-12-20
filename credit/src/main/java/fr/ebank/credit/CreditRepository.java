package fr.ebank.credit;

import fr.ebank.credit.CreditRequest.Channel;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface CreditRepository extends JpaRepository<CreditEntity, UUID> {
    // PostgreSQL arbitrates concurrent retries without aborting the enclosing transaction.
    @Modifying
    @Query(value = """
            INSERT INTO credit_request (reference, client_id, channel, submission_id, amount, months, credit_type, status)
            VALUES (:reference, :clientId, :channel, :submissionId, :amount, :months, :creditType, 'PENDING')
            ON CONFLICT (client_id, channel, submission_id) DO NOTHING
            """, nativeQuery = true)
    int insert(UUID reference, String clientId, String channel, UUID submissionId, BigDecimal amount, int months,
               String creditType);

    Optional<CreditEntity> findByClientIdAndChannelAndSubmissionId(String clientId, Channel channel, UUID submissionId);

    List<CreditEntity> findByClientIdOrderBySubmittedAtDescReferenceAsc(String clientId);

    Optional<CreditEntity> findByClientIdAndReference(String clientId, UUID reference);

    List<CreditEntity> findAllByOrderBySubmittedAtDescReferenceAsc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select credit from CreditEntity credit where credit.reference = :reference")
    Optional<CreditEntity> lock(UUID reference);

    @Query(value = """
            SELECT count(*) FILTER (WHERE status = 'PENDING') AS pending,
                   count(*) FILTER (WHERE status = 'ACCEPTED') AS accepted,
                   count(*) FILTER (WHERE status = 'REJECTED') AS rejected,
                   CAST(avg(extract(epoch FROM (decided_at - submitted_at))) AS double precision) AS "averageDecisionSeconds"
            FROM credit_request
            WHERE (CAST(:from AS timestamptz) IS NULL OR submitted_at >= :from)
              AND (CAST(:until AS timestamptz) IS NULL OR submitted_at < :until)
            """, nativeQuery = true)
    DashboardProjection dashboard(Instant from, Instant until);

    interface DashboardProjection {
        long getPending();
        long getAccepted();
        long getRejected();
        Double getAverageDecisionSeconds();
    }
}
