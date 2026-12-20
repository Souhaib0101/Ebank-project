package net.montaki.ebankbot.credit;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import jakarta.annotation.PreDestroy;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
class McpCreditTools implements CreditTools {
    private final URI endpoint;
    private final RestClient oidc;
    private final String secret;
    private final JsonMapper json = new JsonMapper();
    private final Object tokenLock = new Object();
    private McpSyncClient client;
    private String accessToken;
    private Instant expires = Instant.EPOCH;

    McpCreditTools(@Value("${ebank.credit.mcp-url:http://localhost:8059/mcp}") URI endpoint,
                   @Value("${ebank.credit.oidc-issuer:http://localhost:8080/auth/realms/ebank}") String issuer,
                   @Value("${ebank.credit.service-secret:}") String secret) {
        this.endpoint = endpoint;
        this.secret = secret;
        var factory = new JdkClientHttpRequestFactory();
        factory.setReadTimeout(Duration.ofSeconds(6));
        this.oidc = RestClient.builder().baseUrl(issuer).requestFactory(factory).build();
    }

    @Override
    public synchronized JsonNode call(String name, Map<String, Object> arguments) {
        JsonNode payload;
        try {
            var response = session().callTool(new CallToolRequest(name, arguments));
            if (Boolean.TRUE.equals(response.isError())) throw new Failure(503);
            payload = response.structuredContent() == null
                    ? response.content().stream().filter(TextContent.class::isInstance).map(TextContent.class::cast)
                            .findFirst().map(item -> json.readTree(item.text())).orElseThrow()
                    : json.valueToTree(response.structuredContent());
        } catch (RuntimeException failure) {
            close();
            throw new Failure(503);
        }
        if (payload.has("status")) throw new Failure(payload.path("status").asInt(503));
        if (!payload.has("data")) throw new Failure(503);
        return payload.get("data");
    }

    private McpSyncClient session() {
        if (client == null) {
            String base = endpoint.getScheme() + "://" + endpoint.getRawAuthority();
            var transport = HttpClientStreamableHttpTransport.builder(base)
                    .endpoint(endpoint.getRawPath()).openConnectionOnStartup(false)
                    .connectTimeout(Duration.ofSeconds(6))
                    .httpRequestCustomizer((request, method, uri, body, context) ->
                            request.setHeader("Authorization", "Bearer " + token()))
                    .build();
            client = McpClient.sync(transport).requestTimeout(Duration.ofSeconds(15)).build();
            client.initialize();
        }
        return client;
    }

    private String token() {
        synchronized (tokenLock) {
            return refreshToken();
        }
    }

    private String refreshToken() {
        Instant now = Instant.now();
        if (accessToken != null && now.isBefore(expires)) return accessToken;
        var body = new LinkedMultiValueMap<String, String>();
        body.add("grant_type", "client_credentials");
        body.add("client_id", "ebank-telegram");
        body.add("client_secret", secret);
        JsonNode response = oidc.post().uri("/protocol/openid-connect/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(body).retrieve().body(JsonNode.class);
        if (response == null || !response.path("access_token").isString()) throw new Failure(503);
        accessToken = response.path("access_token").asText();
        expires = now.plusSeconds(Math.max(0, response.path("expires_in").asLong() - 20));
        return accessToken;
    }

    @PreDestroy
    synchronized void close() {
        if (client != null) {
            client.close();
            client = null;
        }
        synchronized (tokenLock) {
            accessToken = null;
        }
    }
}
