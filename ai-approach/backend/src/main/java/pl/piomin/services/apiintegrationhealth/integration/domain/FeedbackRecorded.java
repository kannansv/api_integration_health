package pl.piomin.services.apiintegrationhealth.integration.domain;

import java.time.Instant;

public record FeedbackRecorded(String integrationId, String feedback, Instant submittedAt)
        implements IntegrationHealthEvent {
}