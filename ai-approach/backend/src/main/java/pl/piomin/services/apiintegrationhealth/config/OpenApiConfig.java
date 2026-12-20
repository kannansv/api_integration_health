package pl.piomin.services.apiintegrationhealth.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.boot.info.BuildProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean
    OpenAPI integrationHealthOpenApi(ObjectProvider<BuildProperties> buildProperties) {
        String version = buildProperties.getIfAvailable(() -> null) == null
                ? "1.0.0"
                : buildProperties.getIfAvailable().getVersion();
        return new OpenAPI()
                .info(new Info()
                        .title("API Integration Health")
                        .version(version)
                        .description("Operations API. Health and history projections are eventually consistent; " +
                                "after a 201 or 202 command, a GET may return the previous version briefly."))
                .components(new Components().addSecuritySchemes("bearer",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")));
    }
}