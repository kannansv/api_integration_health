package pl.piomin.services.apiintegrationhealth.integration.command;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.ai")
public record AiProperties(boolean enabled, String model) {
}
