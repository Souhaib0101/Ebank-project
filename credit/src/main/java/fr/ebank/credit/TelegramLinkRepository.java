package fr.ebank.credit;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface TelegramLinkRepository extends JpaRepository<TelegramLinkEntity, Long> {
    boolean existsByClientId(String clientId);

    @Modifying
    @Query(value = """
            INSERT INTO telegram_link_code (client_id, code, expires_at) VALUES (:clientId, :code, :expiresAt)
            ON CONFLICT (client_id) DO UPDATE SET code = EXCLUDED.code, expires_at = EXCLUDED.expires_at
            """, nativeQuery = true)
    void issueCode(String clientId, UUID code, Instant expiresAt);

    @Query(value = """
            DELETE FROM telegram_link_code WHERE code = :code AND expires_at > clock_timestamp()
            RETURNING client_id
            """, nativeQuery = true)
    Optional<String> consumeCode(UUID code);

    @Modifying
    @Query(value = """
            INSERT INTO telegram_identity (telegram_id, client_id) VALUES (:telegramId, :clientId)
            ON CONFLICT DO NOTHING
            """, nativeQuery = true)
    int tryLink(long telegramId, String clientId);

    @Modifying
    @Query(value = "DELETE FROM telegram_link_code WHERE client_id = :clientId", nativeQuery = true)
    void revokeCode(String clientId);

    @Modifying
    @Query("delete from TelegramLinkEntity link where link.clientId = :clientId")
    void unlink(String clientId);

    @Modifying
    @Query("delete from TelegramLinkEntity link where link.telegramId = :telegramId")
    void unlinkTelegram(long telegramId);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select link from TelegramLinkEntity link where link.telegramId = :telegramId")
    Optional<TelegramLinkEntity> lock(long telegramId);
}
