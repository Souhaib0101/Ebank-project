package fr.ebank.credit;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class TelegramCreditAccess {
    private final CreditService credits;
    private final TelegramIdentity identity;

    TelegramCreditAccess(CreditService credits, TelegramIdentity identity) {
        this.credits = credits;
        this.identity = identity;
    }

    void link(long telegramId, UUID code) {
        identity.redeem(telegramId, code);
    }

    void unlink(long telegramId) {
        identity.unlinkTelegram(telegramId);
    }

    @Transactional
    public CreditRequest submit(long telegramId, CreditRequest.Submission submission) {
        return credits.submit(identity.verifiedClient(telegramId), CreditRequest.Channel.TELEGRAM, submission);
    }

    @Transactional
    public Object status(long telegramId, UUID reference) {
        String clientId = identity.verifiedClient(telegramId);
        return reference == null ? credits.forClient(clientId) : credits.forClient(clientId, reference);
    }
}
