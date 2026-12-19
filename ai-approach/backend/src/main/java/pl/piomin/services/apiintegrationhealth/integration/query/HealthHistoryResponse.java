package pl.piomin.services.apiintegrationhealth.integration.query;

import pl.piomin.services.apiintegrationhealth.integration.domain.HealthStatus;

import java.time.Instant;
import java.util.List;

public record HealthHistoryResponse(long version, String window, HealthStatus status, String reason, List<String> reasonCodes,
                                    double errorRate, long requestVolume, long p95Latency,
                                    Instant lastSuccess, Instant lastEvent, Instant telemetryReceived,
                                    Instant evaluatedAt) {
    public HealthHistoryResponse {
        reasonCodes = List.copyOf(reasonCodes);
    }
}