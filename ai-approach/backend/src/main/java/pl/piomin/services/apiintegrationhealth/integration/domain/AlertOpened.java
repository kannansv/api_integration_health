package pl.piomin.services.apiintegrationhealth.integration.domain;

import java.time.Instant;

public record AlertOpened(String integrationId, HealthStatus severity, String reason, Instant openedAt)
        implements IntegrationHealthEvent {
}