package net.montaki.ebankbot.telegram;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.util.List;
import java.util.Objects;
import net.montaki.ebankbot.credit.CreditConversation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.bots.DefaultBotOptions;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.TelegramBotsApi;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.User;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.BotSession;
import org.telegram.telegrambots.updatesreceivers.DefaultBotSession;

@Component
@ConditionalOnProperty(name = "telegram.enabled", havingValue = "true")
public class TelegramBot extends TelegramLongPollingBot {
    private static final Logger LOG = LoggerFactory.getLogger(TelegramBot.class);
    private static final String CONFIRM = "credit:";
    private static final String CANCEL = "cancel:";

    private final CreditConversation conversation;
    private final String username;
    private BotSession session;

    TelegramBot(CreditConversation conversation, @Value("${telegram.token}") String token,
                @Value("${telegram.api-root}") String apiRoot, @Value("${telegram.username}") String username) {
        super(options(apiRoot), requiredToken(token));
        this.conversation = conversation;
        this.username = username;
    }

    @PostConstruct
    void register() throws TelegramApiException {
        session = new TelegramBotsApi(DefaultBotSession.class).registerBot(this);
        LOG.info("E-Bank Telegram polling started");
    }

    @PreDestroy
    void stop() {
        if (session != null && session.isRunning()) session.stop();
    }

    @Override
    public void onUpdateReceived(Update update) {
        try {
            if (update.hasMessage() && update.getMessage().hasText()) {
                Message message = update.getMessage();
                if (privateUser(message, message.getFrom())) {
                    send(message.getChatId(), conversation.receive(message.getFrom().getId(), message.getText()));
                }
            } else if (update.hasCallbackQuery()) {
                var callback = update.getCallbackQuery();
                if (callback.getMessage() instanceof Message message && privateUser(message, callback.getFrom())
                        && callback.getData() != null) {
                    String data = callback.getData();
                    long userId = callback.getFrom().getId();
                    AnswerCallbackQuery answer = new AnswerCallbackQuery();
                    answer.setCallbackQueryId(callback.getId());
                    execute(answer);
                    CreditConversation.Reply reply = switch (data) {
                        case "menu:credit" -> conversation.receive(userId, "/credit");
                        case "menu:status" -> conversation.receive(userId, "/statut");
                        case "menu:link" -> conversation.receive(userId, "/lier");
                        default -> draftAction(userId, data);
                    };
                    if (reply != null) send(message.getChatId(), reply);
                }
            }
        } catch (TelegramApiException | RuntimeException exception) {
            LOG.warn("Telegram update could not be processed ({})", exception.getClass().getSimpleName());
        }
    }

    private CreditConversation.Reply draftAction(long userId, String data) {
        if (data.startsWith(CONFIRM)) return conversation.confirm(userId, data.substring(CONFIRM.length()));
        if (data.startsWith(CANCEL)) return conversation.cancelDraft(userId, data.substring(CANCEL.length()));
        return null;
    }

    private boolean privateUser(Message message, User user) {
        return message.isUserMessage() && user != null && !Boolean.TRUE.equals(user.getIsBot())
                && Objects.equals(message.getChatId(), user.getId());
    }

    private void send(long chatId, CreditConversation.Reply reply) throws TelegramApiException {
        SendMessage response = new SendMessage(Long.toString(chatId), reply.text());
        if (reply.submissionId() != null) {
            InlineKeyboardMarkup keyboard = new InlineKeyboardMarkup();
            keyboard.setKeyboard(List.of(List.of(button("Confirmer le dépôt", CONFIRM + reply.submissionId()),
                    button("Annuler", CANCEL + reply.submissionId()))));
            response.setReplyMarkup(keyboard);
        } else if (reply.menu()) {
            InlineKeyboardMarkup keyboard = new InlineKeyboardMarkup();
            keyboard.setKeyboard(List.of(
                    List.of(button("Demander un crédit", "menu:credit"), button("Mes crédits", "menu:status")),
                    List.of(button("Associer mon compte", "menu:link"))));
            response.setReplyMarkup(keyboard);
        }
        execute(response);
    }

    private InlineKeyboardButton button(String label, String data) {
        InlineKeyboardButton button = new InlineKeyboardButton(label);
        button.setCallbackData(data);
        return button;
    }

    @Override
    public String getBotUsername() {
        return username;
    }

    private static DefaultBotOptions options(String root) {
        DefaultBotOptions options = new DefaultBotOptions();
        options.setBaseUrl(root.replaceFirst("/+$", "") + "/bot");
        options.setAllowedUpdates(List.of("message", "callback_query"));
        return options;
    }

    private static String requiredToken(String token) {
        if (token.isBlank()) throw new IllegalArgumentException("Configurez TELEGRAM_BOT_TOKEN.");
        return token;
    }
}
