package fr.ebank.credit;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "telegram_identity")
class TelegramLinkEntity {
    @Id
    private Long telegramId;
    private String clientId;

    protected TelegramLinkEntity() {}

    String clientId() {
        return clientId;
    }
}
