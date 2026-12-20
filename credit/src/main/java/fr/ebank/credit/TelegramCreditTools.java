package fr.ebank.credit;

import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springaicommunity.mcp.annotation.McpTool;
import org.springaicommunity.mcp.annotation.McpToolParam;

@Component
public class TelegramCreditTools {
    private final TelegramCreditAccess access;
    private final Validator validator;

    TelegramCreditTools(TelegramCreditAccess access, Validator validator) {
        this.access = access;
        this.validator = validator;
    }

    @McpTool(name = "link_telegram", description = "Associate a Telegram account using a one-time Angular code.")
    public Map<String, Object> link(long telegramId, UUID code) {
        return invoke(telegramId, () -> {
            access.link(telegramId, code);
            return Map.of("linked", true);
        });
    }

    @McpTool(name = "unlink_telegram", description = "Remove the association for the Telegram identity supplied by the bot.")
    public Map<String, Object> unlink(long telegramId) {
        return invoke(telegramId, () -> {
            access.unlink(telegramId);
            return Map.of("linked", false);
        });
    }

    @McpTool(name = "submit_credit", description = "Submit a draft only after the bot receives explicit confirmation.")
    public Map<String, Object> submit(long telegramId, UUID submissionId, BigDecimal amount, Integer months,
                                      @McpToolParam(description = "PERSONAL, AUTO, MORTGAGE or BUSINESS",
                                              required = false) CreditRequest.CreditType creditType) {
        return invoke(telegramId, () -> {
            var request = new CreditRequest.Submission(submissionId, amount, months, creditType);
            if (!validator.validate(request).isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Demande invalide.");
            }
            return access.submit(telegramId, request);
        });
    }

    @McpTool(name = "credit_status", description = "List the linked customer's requests or read one by reference.")
    public Map<String, Object> status(long telegramId,
                                      @McpToolParam(description = "Optional credit reference", required = false) UUID reference) {
        return invoke(telegramId, () -> access.status(telegramId, reference));
    }

    private Map<String, Object> invoke(long telegramId, Supplier<Object> action) {
        if (telegramId <= 0) {
            return Map.of("status", 400);
        }
        try {
            return Map.of("data", action.get());
        } catch (ResponseStatusException exception) {
            return Map.of("status", exception.getStatusCode().value());
        }
    }
}
