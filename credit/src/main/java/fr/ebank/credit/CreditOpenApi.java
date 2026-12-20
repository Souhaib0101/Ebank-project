package fr.ebank.credit;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class CreditOpenApi {
    @Bean
    OpenAPI creditContract() {
        String auth = "keycloak";
        return new OpenAPI()
                .info(new Info().title("E-Bank · Demandes de crédit").version("1"))
                .addServersItem(new Server().url("/"))
                .components(new Components().addSecuritySchemes(auth,
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(auth));
    }
}
