# Architecture E‑Bank

```mermaid
flowchart LR
    CA["Client · Angular"] -->|"1. Connexion puis confirmation"| GW["Spring Cloud Gateway"]
    CO["Conseiller · Angular"] -->|"Consulte, décide et filtre"| GW
    GW <-->|"OpenID Connect · Authorization Code + PKCE"| KC["Keycloak"]
    GW -->|"JWT · API crédits"| CR["Service crédit · Spring Boot"]
    GW -->|"JWT · notifications du client"| NO["Service notifications · Spring Boot"]
    GW -->|"Conseiller"| CU["Service clients · H2"]
    GW -->|"Conseiller"| AC["Service comptes · H2"]
    AC -->|"OpenFeign · Resilience4j"| CU
    GW -->|"Assistant web facultatif · conseiller"| BOT
    GW -.->|"Résolution des services"| ER["Eureka"]
    CR -.->|"Enregistrement"| ER
    NO -.->|"Enregistrement"| ER

    CT["Même client · Telegram privé"] -->|"2. Code puis confirmation"| TG["Telegram Bot API"]
    TG <-->|"Long polling · from.id"| BOT["Bot Java · TelegramBots et Spring AI"]
    BOT <-->|"MCP Streamable HTTP · JWT de service"| MCP["Spring AI MCP · intégré au service crédit"]
    BOT -->|"Client credentials"| KC
    MCP -->|"Association, dépôt et suivi"| CR
    CR -.->|"JWKS · validation du JWT"| KC
    NO -.->|"JWKS · validation du JWT"| KC

    CR <-->|"Demandes, association et outbox"| CDB[("PostgreSQL · crédit")]
    CR -->|"SUBMITTED / DECIDED après commit ; clé = référence"| K["Kafka · credit.events.v1"]
    K -->|"DECIDED · groupe ebank-notifications-v1"| NO
    NO <-->|"Insertion unique par eventId"| NDB[("PostgreSQL · notifications")]
    KC --- KDB[("PostgreSQL · Keycloak")]
```

## Identité et autorisations

- **Angular** : Keycloak délivre un jeton d’accès après le flux Authorization Code avec PKCE. Le navigateur envoie le JWT aux routes publiques via la Gateway. Les services Spring valident l’émetteur, l’audience et la signature, puis imposent les droits. Le client est identifié par `sub`. Une référence appartenant à un autre client renvoie `404`.
- **Telegram** : une session Angular cliente génère un UUID valable cinq minutes. Le bot n’accepte l’association et les dépôts qu’en conversation privée. Il transmet au serveur MCP l’identifiant `from.id` provenant de Telegram. Le service crédit consomme le code et crée une association unique dans une transaction. Le bot ne détermine jamais le `sub` du client.
- **MCP interne** : `/mcp` est accessible sur le réseau Compose, avec le rôle `telegram-service` et le client autorisé `ebank-telegram`. Le bot obtient un jeton par Client Credentials et l’envoie à chaque appel. La Gateway ne publie pas `/mcp`. Avant chaque dépôt ou consultation Telegram, le service vérifie l’association.

## Dépôt, décision et diffusion Kafka

Les nouveaux services crédit et notifications utilisent Spring Data JPA et Hibernate sur deux bases PostgreSQL distinctes. Flyway versionne les schémas et Hibernate les valide au démarrage. Les insertions qui doivent rester atomiques en cas de concurrence utilisent `ON CONFLICT`.

Une demande reçoit une référence UUID distincte de l’identifiant de soumission. Une tentative répétée avec le même identifiant, pour le même client et le même canal, retrouve la demande enregistrée si les valeurs sont identiques. Les brouillons Telegram vivent quinze minutes en mémoire. Sans confirmation, aucune écriture de demande n’a lieu.

Le type de crédit (personnel, auto, immobilier ou professionnel) fait partie des valeurs confirmées et comparées lors d’une nouvelle tentative. La migration classe les dossiers existants en crédit personnel ; les anciens clients API qui omettent le type conservent ce comportement. Le bot peut aussi dissocier son compte Telegram via MCP.

Le service enregistre la demande ou la décision et l’événement d’outbox dans la même transaction PostgreSQL. Le relais ne lit que des transactions validées. Il attend l’acquittement Kafka avant de retirer l’événement de l’outbox. Une panne entre l’acquittement et la suppression peut entraîner une remise du même `eventId`. À la consommation, PostgreSQL impose l’unicité de cet identifiant ; l’offset Kafka est acquitté après l’insertion.

Le tableau de bord lit les demandes dans la base du service crédit. Les filtres définissent une période de **dépôt** en UTC, bornes calendaires incluses. Le délai moyen est la moyenne de `decided_at - submitted_at` sur les demandes traitées de cette période. Sans décision, l’API renvoie `null` pour la moyenne.
