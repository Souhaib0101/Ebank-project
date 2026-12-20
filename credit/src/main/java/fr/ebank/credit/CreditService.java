package fr.ebank.credit;

import static fr.ebank.credit.CreditRequest.*;

import fr.ebank.common.CreditEvent;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class CreditService {
    private final CreditRepository requests;
    private final CreditOutbox outbox;

    CreditService(CreditRepository requests, CreditOutbox outbox) {
        this.requests = requests;
        this.outbox = outbox;
    }

    @Transactional
    public CreditRequest submit(String clientId, Channel channel, Submission submission) {
        int inserted = requests.insert(UUID.randomUUID(), clientId, channel.name(), submission.submissionId(),
                submission.amount(), submission.months(), submission.creditType().name());
        CreditRequest saved = requests.findByClientIdAndChannelAndSubmissionId(clientId, channel, submission.submissionId())
                .orElseThrow().request();
        if (inserted == 1) {
            outbox.add(CreditEvent.Kind.SUBMITTED, clientId, saved);
        } else if (saved.amount().compareTo(submission.amount()) != 0 || saved.months() != submission.months()
                || saved.creditType() != submission.creditType()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cet identifiant désigne déjà un autre dépôt.");
        }
        return saved;
    }

    List<CreditRequest> forClient(String clientId) {
        return requests.findByClientIdOrderBySubmittedAtDescReferenceAsc(clientId).stream().map(CreditEntity::request).toList();
    }

    CreditRequest forClient(String clientId, UUID reference) {
        return requests.findByClientIdAndReference(clientId, reference).orElseThrow(CreditService::missing).request();
    }

    List<CreditRequest> all() {
        return requests.findAllByOrderBySubmittedAtDescReferenceAsc().stream().map(CreditEntity::request).toList();
    }

    @Transactional
    public CreditRequest decide(UUID reference, String advisorId, Ruling ruling) {
        CreditEntity row = requests.lock(reference).orElseThrow(CreditService::missing);
        if (row.request().status() != Status.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cette demande a déjà été traitée.");
        }
        row.decide(advisorId, ruling, Instant.now());
        CreditRequest decided = row.request();
        outbox.add(CreditEvent.Kind.DECIDED, row.clientId(), decided);
        return decided;
    }

    Dashboard dashboard(LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La date de début dépasse la date de fin.");
        }
        CreditRepository.DashboardProjection stats = requests.dashboard(
                from == null ? null : from.atStartOfDay().toInstant(ZoneOffset.UTC),
                to == null ? null : to.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC));
        return new Dashboard(stats.getPending(), stats.getAccepted(), stats.getRejected(), stats.getAverageDecisionSeconds());
    }

    private static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Demande introuvable.");
    }
}
