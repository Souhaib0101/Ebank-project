package fr.ebank.credit;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CreditRequest(
        UUID reference, Channel channel, BigDecimal amount, int months, CreditType creditType, Status status,
        Instant submittedAt, Instant decidedAt, String reason
) {
    public enum Channel { ANGULAR, TELEGRAM }
    public enum CreditType { PERSONAL, AUTO, MORTGAGE, BUSINESS }
    public enum Status { PENDING, ACCEPTED, REJECTED }
    public enum Decision { ACCEPTED, REJECTED }

    public record Submission(
            @NotNull UUID submissionId,
            @NotNull @DecimalMin("1") @DecimalMax("10000000") @Digits(integer = 8, fraction = 2)
            BigDecimal amount,
            @NotNull @Min(1) @Max(360) Integer months,
            CreditType creditType
    ) {
        public Submission {
            if (creditType == null) creditType = CreditType.PERSONAL;
        }
    }

    public record Ruling(@NotNull Decision decision, @NotBlank @Size(max = 1000) String reason) {}

    public record Dashboard(long pending, long accepted, long rejected, Double averageDecisionSeconds) {}
}
