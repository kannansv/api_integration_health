package pl.piomin.services.apiintegrationhealth.eventstore;

import pl.piomin.services.apiintegrationhealth.integration.domain.IntegrationHealthEvent;

import java.time.Instant;
import java.util.UUID;

public record StoredEvent(long globalSeq, UUID streamId, long version, IntegrationHealthEvent event,
                          Instant occurredAt) {
}