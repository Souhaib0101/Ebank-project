# E‑Bank — Clients, comptes et demandes de crédit

Cette branche prolonge [ebank-ms-app](https://github.com/Souhaib0101/ebank-ms-app) : elle réutilise l’interface Angular/Bootstrap, les services clients et comptes, la Gateway, Eureka et le bot **Java/Spring Boot**. Elle ajoute le parcours de crédit sécurisé du sujet, de la confirmation du client à la notification de la décision.

[Architecture](#architecture) · [Démarrage](#démarrage) · [Captures](#captures) · [Swagger UI](http://localhost:4200/swagger-ui.html)

## Fonctionnalités

| Profil | Parcours |
| --- | --- |
| Client web | Déposer un crédit personnel, auto, immobilier ou professionnel ; consulter ses demandes et ses notifications ; associer son compte Telegram. |
| Client Telegram | En conversation privée, confirmer un dépôt, consulter son statut ou dissocier son compte via le bot Java et MCP. |
| Conseiller | Filtrer le tableau de bord par période, accepter ou refuser une demande avec un motif, et accéder aux écrans clients et comptes. |

## Architecture

[![Schéma E-Bank : Angular et Telegram accèdent au service crédit via la Gateway et MCP ; Keycloak gère les identités et Kafka alimente les notifications.](docs/screenshots/01-architecture.png)](docs/screenshots/01-architecture.png)

Le service crédit conserve les demandes et les événements dans PostgreSQL. Une fois la transaction validée, les événements sont publiés sur Kafka. Le service de notifications les traite séparément et déduplique les décisions rejouées.

[Voir le diagramme Mermaid et les détails techniques](docs/architecture.md).

## Démarrage

Prérequis : Docker et Docker Compose v2 ; port local `4200` disponible.

1. Copiez `.env.example` dans `.env` (`cp .env.example .env`, ou `Copy-Item .env.example .env` sous PowerShell).
2. Démarrez la pile :

   ```sh
   docker compose up -d --build
   docker compose ps
   ```

3. Ouvrez <http://localhost:4200>. Au premier lancement, attendez l’import du realm Keycloak et l’enregistrement dans Eureka. Au besoin : `docker compose logs -f gateway discovery keycloak credit notifications ebank-bot`.

| Compte fictif | Mot de passe | Accès |
| --- | --- | --- |
| `client.demo` | `Client-demo-2026!` | Dépôt, association Telegram, demandes et notifications personnelles |
| `client.autre` | `Autre-demo-2026!` | Vérification de l’isolation entre clients |
| `conseiller.demo` | `Conseiller-demo-2026!` | Traitement, tableau de bord et écrans historiques clients/comptes |

Les services clients et comptes conservent les bases H2 de l’ancien projet. Le crédit, les notifications et Keycloak utilisent chacun leur propre PostgreSQL. `docker compose down` conserve les volumes.

### Telegram réel

Créez un bot avec [BotFather](https://t.me/BotFather), renseignez `TELEGRAM_BOT_TOKEN` et `TELEGRAM_BOT_USERNAME` dans `.env`, puis passez `EBANK_TELEGRAM_ENABLED` à `true`. Relancez avec `docker compose up -d ebank-bot`. Ouvrez une conversation privée et envoyez `/start` pour afficher le menu. Les commandes sont `/lier CODE`, `/credit`, `/annuler`, `/statut [RÉFÉRENCE]` et `/delier` (`/unlink`).

Le dépôt Telegram fonctionne sans clé de modèle IA. L’assistant web historique reste facultatif : `EBANK_ASSISTANT_ENABLED=true`, `EBANK_CHAT_PROVIDER=openai` et une clé dans `OPENAI_API_KEY`. La configuration par défaut de cet assistant utilise Groq ; `.env.example` indique comment choisir l’API Gemini compatible OpenAI. Discord reste facultatif et limité à l’identifiant configuré dans `DISCORD_ALLOWED_USER_ID`.

## Kafka

Le broker utilise KRaft à l’adresse interne `kafka:9092`. `kafka-init` crée `credit.events.v1` avec trois partitions. Les événements `SUBMITTED` et `DECIDED` ont un `eventId` UUID ; la clé Kafka est la référence de la demande. L’outbox est enregistrée dans la même transaction que le crédit. Le service `notifications` consomme les décisions dans le groupe `ebank-notifications-v1`.

Après vérification d’une notification, on peut rejouer les mêmes événements :

```sh
docker compose stop notifications
docker compose exec kafka /opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server kafka:9092 --group ebank-notifications-v1 --topic credit.events.v1 --reset-offsets --to-earliest --execute
docker compose start notifications
```

## Démonstration

1. Connectez-vous comme `client.demo`. Dans **Mes crédits**, choisissez un type (personnel, auto, immobilier ou professionnel), déposez votre demande et relevez sa référence.
2. Dans **Telegram**, générez le code à usage unique et envoyez `/lier CODE`. Commencez `/credit`, choisissez le type puis saisissez le montant et la durée. Cliquez sur **Annuler** sans confirmer : aucune nouvelle demande ne doit apparaître. Recommencez et cliquez sur **Confirmer le dépôt** : le bot renvoie la seconde référence et le client la retrouve dans Angular.
3. Ouvrez une session `conseiller.demo` dans un autre profil de navigateur et repérez les deux canaux. Exécutez `docker compose stop notifications`, puis décidez sur la demande Telegram avec un motif. Vérifiez le tableau de bord et le filtre par date de dépôt UTC.
4. Avec `client.demo`, vérifiez le statut dans Angular et avec `/statut RÉFÉRENCE` (**extension**). Redémarrez `notifications`, vérifiez la notification dans Angular, puis rejouez le topic : la notification doit rester unique.
5. Vérifiez qu’un autre client obtient **404** sur la référence Telegram et qu’un rôle client obtient **403** sur le tableau de bord et l’API de décision.

## Captures

Les captures Docker et les écrans de connexion, de dépôt et de gestion des comptes proviennent d’une pile Docker Compose avec des données de démonstration. Les services ont été compilés localement avant d’être intégrés aux images.

### Docker et Kafka

![Sortie de docker compose ps : services E-Bank, Kafka, Keycloak et bases PostgreSQL.](docs/screenshots/05-docker-services.png)

`kafka-init` se termine après avoir créé le topic. Le broker Kafka reste actif.

![Description du topic Kafka credit.events.v1 depuis son conteneur Docker.](docs/screenshots/06-docker-kafka.png)

### Connexion et demande de crédit

![Écran de connexion Keycloak d’E-Bank.](docs/screenshots/07-connexion-keycloak.png)

![Formulaire Angular : demande de crédit auto, montant et durée.](docs/screenshots/08-depot-credit-angular.png)

![Confirmation du dépôt Angular avec la référence de la demande et son statut.](docs/screenshots/09-credit-enregistre.png)

### Gestion des comptes bancaires

![Espace conseiller : liste des comptes bancaires fictifs et de leurs soldes.](docs/screenshots/10-comptes-bancaires.png)

### Traitement et suivi des demandes

Les trois captures suivantes proviennent du scénario automatisé Angular avec une API Telegram simulée.

#### Tableau de bord conseiller

![Tableau de bord conseiller : indicateurs par période et traitement des demandes de crédit.](docs/screenshots/02-conseiller-dashboard.png)

#### Espace client

![Historique client : types de crédit et demandes déposées depuis Angular et Telegram.](docs/screenshots/03-client-credits.png)

#### Notification après rejeu Kafka

![Espace notifications : décision de crédit affichée une seule fois après le rejeu Kafka.](docs/screenshots/04-client-notification.png)

## Vérifications automatisées

Prérequis supplémentaires : JDK 21, Maven 3.9+ et Node.js 22.12+.

```sh
mvn -pl ebank-bot test
npm ci --prefix angular-front
npm test --prefix angular-front

docker compose -f compose.yaml -f tests/compose.test.yaml up -d --build
mvn -pl ebank-bot -am -DskipTests package
npm ci --prefix tests
npm exec --prefix tests -- playwright install chromium
npm test --prefix tests
```

Le scénario Playwright utilise Keycloak, PostgreSQL, Kafka et le **vrai bot Java et serveur MCP**, avec une API Telegram locale simulée. Il contrôle aussi le routage des services historiques, Swagger, l’API MCP interne, les accès par rôle et la déduplication des dépôts et événements. Il est réservé aux données fictives : il dépose des demandes et rejoue le topic. Pour un navigateur déjà installé, définissez `PLAYWRIGHT_CHANNEL` (`msedge` ou `chrome`).
