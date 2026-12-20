package fr.ebank.credit;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class TelegramIdentity {
    private final TelegramLinkRepository links;

    TelegramIdentity(TelegramLinkRepository links) {
        this.links = links;
    }

    @Transactional
    public LinkCode issue(String clientId) {
        if (linked(clientId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Un compte Telegram est déjà associé.");
        }
        LinkCode code = new LinkCode(UUID.randomUUID(), Instant.now().plus(5, ChronoUnit.MINUTES));
        links.issueCode(clientId, code.code(), code.expiresAt());
        return code;
    }

    boolean linked(String clientId) {
        return links.existsByClientId(clientId);
    }

    @Transactional
    public void redeem(long telegramId, UUID code) {
        String clientId = links.consumeCode(code)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Code invalide ou expiré."));
        int inserted = links.tryLink(telegramId, clientId);
        if (inserted == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Un des comptes est déjà associé.");
        }
    }

    @Transactional
    public void unlink(String clientId) {
        links.revokeCode(clientId);
        links.unlink(clientId);
    }

    @Transactional
    public void unlinkTelegram(long telegramId) {
        links.unlinkTelegram(telegramId);
    }

    String verifiedClient(long telegramId) {
        return links.lock(telegramId).map(TelegramLinkEntity::clientId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Compte Telegram non associé."));
    }

    record LinkCode(UUID code, Instant expiresAt) {}
}
