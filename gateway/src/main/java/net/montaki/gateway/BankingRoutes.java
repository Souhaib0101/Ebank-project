package net.montaki.gateway;

import java.net.URI;
import java.util.Collection;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.server.WebFilter;

@Configuration
class BankingRoutes {
    @Bean
    RouteLocator publicGatewayRoutes(RouteLocatorBuilder builder,
                               @Value("${EBANK_PUBLIC_URL:http://localhost:4200}") URI origin,
                               @Value("${KEYCLOAK_ROUTE_URI:http://localhost:8080}") String keycloak) {
        return builder.routes()
                .route("customers", route -> route.path("/api/CUSTOMER-SERVICE/customers/**")
                        .filters(filter -> filter.stripPrefix(2)).uri("lb://customer-service"))
                .route("accounts", route -> route.path("/api/EBANK-SERVICE/accounts/**")
                        .filters(filter -> filter.stripPrefix(2)).uri("lb://ebank-service"))
                .route("assistant", route -> route.path("/api/EBANK-BOT/chat", "/api/EBANK-BOT/chatStream")
                        .filters(filter -> filter.stripPrefix(2)).uri("lb://ebank-bot"))
                .route("credit", route -> route.path("/api/credits/**", "/api/advisor/**", "/api/telegram-link/**",
                        "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").uri("lb://credit"))
                .route("notifications", route -> route.path("/api/notifications").uri("lb://notifications"))
                .route("keycloak", route -> route.path("/auth/**").filters(filter -> filter
                        .removeRequestHeader("Forwarded").removeRequestHeader("X-Forwarded-For")
                        .removeRequestHeader("X-Forwarded-Prefix").removeRequestHeader("X-Forwarded-Port")
                        .setRequestHeader("X-Forwarded-Proto", origin.getScheme())
                        .setRequestHeader("X-Forwarded-Host", origin.getAuthority())).uri(keycloak))
                .build();
    }

    @Bean
    SecurityWebFilterChain gatewaySecurity(ServerHttpSecurity http) {
        return http.csrf(ServerHttpSecurity.CsrfSpec::disable)
                .authorizeExchange(rules -> rules
                        .pathMatchers("/api/EBANK-BOT/**", "/api/EBANK-SERVICE/**", "/api/CUSTOMER-SERVICE/**")
                        .access((authentication, exchange) -> authentication.map(auth ->
                                new AuthorizationDecision(auth instanceof JwtAuthenticationToken jwt
                                        && jwt.getToken().getClaimAsMap("realm_access") != null
                                        && jwt.getToken().getClaimAsMap("realm_access").get("roles") instanceof Collection<?> roles
                                        && roles.contains("advisor"))))
                        .anyExchange().permitAll())
                .oauth2ResourceServer(server -> server.jwt(jwt -> {}))
                .build();
    }

    @Bean
    WebFilter angularEntrypoints() {
        Set<String> pages = Set.of("/login", "/credits", "/advisor", "/notifications", "/telegram",
                "/accounts", "/accounts/new", "/customers", "/customers/new", "/bot");
        return (exchange, chain) -> {
            if (exchange.getRequest().getMethod() == HttpMethod.GET
                    && pages.contains(exchange.getRequest().getURI().getPath())) {
                return chain.filter(exchange.mutate().request(request -> request.path("/")).build());
            }
            return chain.filter(exchange);
        };
    }
}
