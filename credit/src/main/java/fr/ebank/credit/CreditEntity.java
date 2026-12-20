package fr.ebank.credit;

import fr.ebank.credit.CreditRequest.Channel;
import fr.ebank.credit.CreditRequest.CreditType;
import fr.ebank.credit.CreditRequest.Ruling;
import fr.ebank.credit.CreditRequest.Status;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "credit_request")
class CreditEntity {
    @Id
    private UUID reference;
    private String clientId;
    private UUID submissionId;
    @Enumerated(EnumType.STRING)
    private Channel channel;
    @Column(precision = 14, scale = 2)
    private BigDecimal amount;
    private int months;
    @Enumerated(EnumType.STRING)
    @Column(length = 16, nullable = false)
    private CreditType creditType;
    @Enumerated(EnumType.STRING)
    private Status status;
    private Instant submittedAt;
    private Instant decidedAt;
    private String advisorId;
    private String reason;

    protected CreditEntity() {}

    String clientId() {
        return clientId;
    }

    CreditRequest request() {
        return new CreditRequest(reference, channel, amount, months, creditType, status, submittedAt, decidedAt, reason);
    }

    void decide(String advisorId, Ruling ruling, Instant at) {
        this.status = Status.valueOf(ruling.decision().name());
        this.advisorId = advisorId;
        this.reason = ruling.reason().strip();
        this.decidedAt = at.isBefore(submittedAt) ? submittedAt : at;
    }
}
