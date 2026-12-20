package fr.ebank.notifications;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import fr.ebank.common.CreditEvent;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.stereotype.Component;
import org.springframework.util.backoff.FixedBackOff;

@Component
class DecisionConsumer {
    private final ObjectMapper json;
    private final NotificationStore notifications;

    DecisionConsumer(ObjectMapper json, NotificationStore notifications) {
        this.json = json;
        this.notifications = notifications;
    }

    @KafkaListener(topics = CreditEvent.TOPIC)
    void receive(String payload) throws JsonProcessingException {
        CreditEvent event = json.readValue(payload, CreditEvent.class);
        if (event.kind() == CreditEvent.Kind.DECIDED) {
            notifications.save(event);
        }
    }

    @Bean
    DefaultErrorHandler decisionRetry() {
        return new DefaultErrorHandler(new FixedBackOff(2000, FixedBackOff.UNLIMITED_ATTEMPTS));
    }
}
