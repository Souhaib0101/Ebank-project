package net.montaki.ebankbot.discord;

import com.zgamelogic.discord.annotations.DiscordController;
import com.zgamelogic.discord.annotations.DiscordMapping;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.montaki.ebankbot.agents.EbankAIAgent;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

@DiscordController
@ConditionalOnProperty(name = {"ebank.discord.enabled", "ebank.assistant.enabled"}, havingValue = "true")
public class DiscordBot {
    private final EbankAIAgent ebankAIAgent;
    private final String allowedUserId;

    public DiscordBot(EbankAIAgent ebankAIAgent, @Value("${ebank.discord.allowed-user-id}") String allowedUserId) {
        this.ebankAIAgent = ebankAIAgent;
        this.allowedUserId = allowedUserId;
    }

    @DiscordMapping
    private void perform(MessageReceivedEvent event){
        if (event.getAuthor().isBot() || event.isFromGuild() || !event.getAuthor().getId().equals(allowedUserId)) return;
        String query = event.getMessage().getContentRaw();
        String response = ebankAIAgent.chat(new Prompt(query));
        event.getChannel().sendMessage(response).queue();
    }


}
