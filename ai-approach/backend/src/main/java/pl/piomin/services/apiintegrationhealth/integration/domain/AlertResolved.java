package pl.piomin.services.apiintegrationhealth.integration.domain;

import java.time.Instant;

public record AlertResolved(String integrationId, Instant resolvedAt) implements IntegrationHealthEvent {
}