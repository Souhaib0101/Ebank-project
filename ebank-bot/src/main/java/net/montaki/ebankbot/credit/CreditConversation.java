package net.montaki.ebankbot.credit;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.StreamSupport;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

@Service
public class CreditConversation {
    private static final BigDecimal MAX = new BigDecimal("10000000");
    private static final Duration TTL = Duration.ofMinutes(15);

    private final Map<Long, Draft> drafts = new HashMap<>();
    private final CreditTools tools;
    private final Clock clock;

    @Autowired
    CreditConversation(CreditTools tools) {
        this(tools, Clock.systemUTC());
    }

    CreditConversation(CreditTools tools, Clock clock) {
        this.tools = tools;
        this.clock = clock;
    }

    public synchronized Reply receive(long telegramId, String message) {
        String text = message.strip();
        String[] command = text.split("\\s+", 2);
        String argument = command.length > 1 ? command[1].strip() : "";
        if (command[0].startsWith("/")) {
            return switch (command[0].split("@", 2)[0]) {
                case "/start", "/help" -> new Reply(
                        "E‑Bank : /lier CODE, /credit, /annuler, /statut [référence], /delier.", null, true);
                case "/lier", "/link" -> link(telegramId, argument);
                case "/delier", "/unlink" -> unlink(telegramId);
                case "/credit" -> start(telegramId);
                case "/annuler", "/cancel" -> cancel(telegramId);
                case "/statut", "/mycredits" -> status(telegramId, argument);
                default -> reply("Utilisez /credit, /annuler ou /statut.");
            };
        }
        Draft draft = active(telegramId);
        return draft == null ? reply("Utilisez /credit pour commencer.") : enter(draft, text);
    }

    public synchronized Reply confirm(long telegramId, String submissionId) {
        Draft draft = active(telegramId);
        if (draft == null || draft.months == null || !draft.id.toString().equals(submissionId)) {
            return reply("Ce récapitulatif est expiré ou fermé. Utilisez /credit ou /statut.");
        }
        try {
            JsonNode saved = tools.call("submit_credit", Map.of("telegramId", telegramId,
                    "submissionId", draft.id.toString(), "amount", draft.amount, "months", draft.months,
                    "creditType", draft.type.name()));
            drafts.remove(telegramId);
            return reply("Demande enregistrée. Référence : " + saved.path("reference").asText());
        } catch (CreditTools.Failure failure) {
            if (failure.status == 403) {
                return reply("Associez d’abord votre compte via Angular et /lier, puis recommencez.");
            }
            return reply("Le résultat du dépôt est indisponible. Réessayez avec le même bouton ou consultez /statut.");
        }
    }

    private Reply start(long telegramId) {
        Instant now = clock.instant();
        drafts.values().removeIf(draft -> !draft.expiresAt.isAfter(now));
        drafts.put(telegramId, new Draft(now.plus(TTL)));
        return reply("Choisissez le type de crédit :\n1. Personnel\n2. Auto\n3. Immobilier\n4. Professionnel");
    }

    public synchronized Reply cancelDraft(long telegramId, String submissionId) {
        Draft draft = active(telegramId);
        if (draft == null || !draft.id.toString().equals(submissionId)) {
            return reply("Ce récapitulatif est expiré ou fermé.");
        }
        return cancel(telegramId);
    }

    private Reply cancel(long telegramId) {
        drafts.remove(telegramId);
        return reply("Le brouillon a été fermé. Consultez /statut pour voir vos demandes enregistrées.");
    }

    private Draft active(long telegramId) {
        Draft draft = drafts.get(telegramId);
        if (draft != null && !draft.expiresAt.isAfter(clock.instant())) {
            drafts.remove(telegramId);
            return null;
        }
        return draft;
    }

    private Reply enter(Draft draft, String text) {
        if (draft.type == null) {
            if (!text.matches("[1-4]")) return reply("Envoyez 1 (personnel), 2 (auto), 3 (immobilier) ou 4 (professionnel).");
            draft.type = CreditType.values()[Integer.parseInt(text) - 1];
            return reply("Quel montant souhaitez-vous emprunter en MAD ? (1 à 10 000 000)");
        }
        if (draft.amount == null) {
            String value = text.replace(',', '.');
            if (!value.matches("\\d{1,8}(\\.\\d{1,2})?")
                    || new BigDecimal(value).compareTo(BigDecimal.ONE) < 0
                    || new BigDecimal(value).compareTo(MAX) > 0) {
                return reply("Saisissez un montant de 1 à 10 000 000 MAD, avec au plus deux décimales.");
            }
            draft.amount = new BigDecimal(value);
            return reply("Indiquez la durée en mois (nombre entier de 1 à 360).");
        }
        if (draft.months != null) return reply("Confirmez avec le bouton du récapitulatif ou envoyez /annuler.");
        if (!text.matches("\\d{1,3}") || Integer.parseInt(text) < 1 || Integer.parseInt(text) > 360) {
            return reply("Indiquez la durée en mois (nombre entier de 1 à 360).");
        }
        draft.months = Integer.valueOf(text);
        return new Reply("Récapitulatif : " + draft.type.label + " — " + draft.amount.toPlainString().replace('.', ',')
                + " MAD sur " + draft.months + " mois. Confirmez pour déposer.", draft.id, false);
    }

    private Reply link(long telegramId, String argument) {
        UUID code = uuid(argument);
        if (code == null) return reply("Utilisez /lier CODE avec le code généré depuis votre espace Angular.");
        try {
            tools.call("link_telegram", Map.of("telegramId", telegramId, "code", code.toString()));
            drafts.remove(telegramId);
            return reply("Compte Telegram associé. Envoyez /credit pour déposer une demande.");
        } catch (CreditTools.Failure failure) {
            return reply(switch (failure.status) {
                case 404 -> "Code invalide ou expiré. Générez un nouveau code dans Angular.";
                case 409 -> "Un des comptes est déjà associé. Vérifiez l’association dans Angular.";
                default -> "Association indisponible pour le moment. Vérifiez son état dans Angular.";
            });
        }
    }

    private Reply status(long telegramId, String argument) {
        UUID reference = uuid(argument);
        if (!argument.isEmpty() && reference == null) return reply("Utilisez /statut ou /statut RÉFÉRENCE (UUID).");
        try {
            JsonNode result = tools.call("credit_status", reference == null ? Map.of("telegramId", telegramId)
                    : Map.of("telegramId", telegramId, "reference", reference.toString()));
            List<JsonNode> requests = reference == null
                    ? StreamSupport.stream(result.spliterator(), false).limit(10).toList() : List.of(result);
            if (requests.isEmpty()) return reply("Vous n’avez aucune demande enregistrée.");
            StringBuilder message = new StringBuilder(reference == null
                    ? "Vos 10 dernières demandes au maximum" : "Statut de la demande");
            for (JsonNode request : requests) {
                String label = switch (request.path("status").asText()) {
                    case "PENDING" -> "En attente";
                    case "ACCEPTED" -> "Acceptée";
                    case "REJECTED" -> "Refusée";
                    default -> "Indisponible";
                };
                message.append('\n').append(request.path("reference").asText()).append(" — ").append(label);
                if (request.path("creditType").isString()) {
                    message.append(" — ").append(CreditType.valueOf(request.path("creditType").asText()).label);
                }
            }
            return reply(message.toString());
        } catch (CreditTools.Failure failure) {
            return reply(switch (failure.status) {
                case 403 -> "Associez votre compte Telegram depuis Angular.";
                case 404 -> "Demande introuvable.";
                default -> "Le suivi est temporairement indisponible.";
            });
        }
    }

    private Reply unlink(long telegramId) {
        drafts.remove(telegramId);
        try {
            tools.call("unlink_telegram", Map.of("telegramId", telegramId));
            return reply("Compte Telegram dissocié. Vous pouvez générer un nouveau code dans Angular.");
        } catch (CreditTools.Failure failure) {
            return reply("La dissociation est indisponible. Réessayez ou vérifiez l’association dans Angular.");
        }
    }

    private UUID uuid(String value) {
        try {
            UUID id = UUID.fromString(value);
            return id.toString().equalsIgnoreCase(value) ? id : null;
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private Reply reply(String text) {
        return new Reply(text, null, false);
    }

    public record Reply(String text, UUID submissionId, boolean menu) {}

    private enum CreditType {
        PERSONAL("Crédit personnel"), AUTO("Crédit auto"), MORTGAGE("Crédit immobilier"),
        BUSINESS("Crédit professionnel");

        final String label;

        CreditType(String label) {
            this.label = label;
        }
    }

    private static class Draft {
        final UUID id = UUID.randomUUID();
        final Instant expiresAt;
        CreditType type;
        BigDecimal amount;
        Integer months;

        Draft(Instant expiresAt) {
            this.expiresAt = expiresAt;
        }
    }
}
